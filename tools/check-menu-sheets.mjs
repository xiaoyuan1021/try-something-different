import assert from "node:assert/strict";
import { createHash } from "node:crypto";
import { readFileSync, readdirSync } from "node:fs";

const assets = new URL("../app/src/main/assets/", import.meta.url);
const directory = new URL("menu-sheets/", assets);
const readJson = (name) => JSON.parse(readFileSync(new URL(name, assets), "utf8"));
const pages = readJson("menu-sheets.json");
const items = new Map(["chain-menu.json", "dining-deals.json"].flatMap((name) =>
  readJson(name).items.map((item) => [item.id, item])));
const kinds = new Set(["图鉴", "门店价目表", "口味与热量参考"]);
const scenes = new Set(["meal", "drink"]);

export function jpegDimensions(bytes, id) {
  assert(bytes.length >= 8 && bytes.readUInt16BE(0) === 0xffd8 && bytes.readUInt16BE(bytes.length - 2) === 0xffd9,
    `Invalid JPEG for ${id}`);
  let marker = 2;
  while (marker + 9 < bytes.length) {
    assert.equal(bytes[marker], 0xff, `Invalid JPEG marker for ${id}`);
    const tag = bytes[marker + 1];
    if (tag === 0xff) {
      marker += 1;
      continue;
    }
    const length = bytes.readUInt16BE(marker + 2);
    assert(length >= 2 && marker + 2 + length <= bytes.length, `Invalid JPEG segment for ${id}`);
    if ([0xc0, 0xc1, 0xc2].includes(tag)) {
      assert(length >= 8, `Missing JPEG frame sizes for ${id}`);
      return [bytes.readUInt16BE(marker + 7), bytes.readUInt16BE(marker + 5)];
    }
    if (tag === 0xda || tag === 0xd9) break;
    marker += 2 + length;
  }
  assert.fail(`JPEG dimensions unavailable for ${id}`);
}

assert(Array.isArray(pages) && pages.length > 0, "The menu gallery has no pages");
const files = new Set(readdirSync(directory));
const presentScenes = new Set();
const hashes = new Set();
const matchedProducts = new Set();
let crops = 0;

for (const page of pages) {
  assert(typeof page.id === "string" && /^[a-zA-Z0-9_-]{1,80}$/.test(page.id), "Invalid menu sheet ID");
  const name = page.id + ".jpg";
  assert(files.delete(name), `Missing or repeated menu sheet ${name}`);
  for (const field of ["brand", "title", "credit"]) {
    assert(typeof page[field] === "string" && page[field].trim().length > 0, `Missing ${field} for ${page.id}`);
  }
  assert(kinds.has(page.kind) && scenes.has(page.scene), `Unknown kind or scene for ${page.id}`);
  presentScenes.add(page.scene);
  const bytes = readFileSync(new URL(name, directory));
  const hash = createHash("sha256").update(bytes).digest("hex");
  assert(!hashes.has(hash), `Duplicate image for ${page.id}`);
  hashes.add(hash);
  const [width, height] = jpegDimensions(bytes, page.id);
  assert(width > 0 && height > 0 && width <= 12_000 && height <= 12_000, `Unsupported sizes for ${page.id}`);
  assert.deepEqual([page.width, page.height], [width, height], `Menu sheet dimensions differ for ${page.id}`);
  assert(Array.isArray(page.products), `Missing products list for ${page.id}`);
  const pageItems = new Set();
  for (const crop of page.products) {
    const item = items.get(crop.itemId);
    assert(item && item.brand === page.brand && (item.category === "MEAL" ? "meal" : "drink") === page.scene,
      `Wrong item, brand, or scene for ${page.id} / ${crop.itemId}`);
    assert(!pageItems.has(crop.itemId), `Repeated product in ${page.id} / ${crop.itemId}`);
    pageItems.add(crop.itemId);
    assert(typeof crop.label === "string" && crop.label.trim().length > 0, `Missing crop label for ${crop.itemId}`);
    assert(Array.isArray(crop.rect) && crop.rect.length === 4 && crop.rect.every(Number.isFinite),
      `Invalid coordinates for ${crop.itemId}`);
    const [x, y, w, h] = crop.rect;
    assert(x >= 0 && x < 1 && y >= 0 && y < 1 && w > 0 && h > 0 && x + w <= 1.000001 && y + h <= 1.000001,
      `Crop falls outside ${page.id} / ${crop.itemId}`);
    matchedProducts.add(crop.itemId);
    crops += 1;
  }
}
assert.equal(files.size, 0, `Unlisted menu sheets: ${[...files].join(", ")}`);
assert.deepEqual(presentScenes, scenes, "Both food and drink must have gallery pages");
console.log(`${pages.length} menu sheets and ${crops} crops for ${matchedProducts.size} distinct products passed validation.`);
