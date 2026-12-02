import assert from "node:assert/strict";
import { createHash } from "node:crypto";
import { readFileSync, readdirSync } from "node:fs";

const assets = new URL("../app/src/main/assets/", import.meta.url);
const directory = new URL("menu-sheets/", assets);
const readJson = (name) => JSON.parse(readFileSync(new URL(name, assets), "utf8"));
const pages = readJson("menu-sheets.json");
const items = new Map(readJson("chain-menu.json").items.map((item) => [item.id, item]));
const reviews = new Map(Object.entries(JSON.parse(readFileSync(new URL("menu-sheet-reviews.json", import.meta.url), "utf8"))));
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

function checkRectangle(rect, id) {
  assert(Array.isArray(rect) && rect.length === 4 && rect.every(Number.isFinite),
    `Invalid coordinates for ${id}`);
  const [x, y, width, height] = rect;
  assert(x >= 0 && x < 1 && y >= 0 && y < 1 && width > 0 && height > 0 &&
    x + width <= 1.000001 && y + height <= 1.000001, `Crop falls outside ${id}`);
}

export function checkProductTarget(crop, page, item) {
  const id = `${page.id} / ${crop.itemId}`;
  assert.equal(crop.label, item.title, `Menu crop title does not match the catalog product for ${id}`);
  if (Object.hasOwn(crop, "target")) {
    assert.equal(crop.target, "menuRow", `Unknown product target for ${id}`);
    assert.equal(page.kind, "门店价目表", `Menu row must belong to a store price list for ${id}`);
    assert(crop.cover !== true && !Object.hasOwn(crop, "coverRect"), `Menu row cannot be a cover for ${id}`);
  }
}

function containsCenter([x, y, width, height], [productX, productY, productWidth, productHeight]) {
  const centerX = productX + productWidth / 2;
  const centerY = productY + productHeight / 2;
  return centerX >= x && centerX <= x + width && centerY >= y && centerY <= y + height;
}

export function checkProductSeparation(page) {
  for (const product of page.products) {
    for (const other of page.products) {
      if (product === other) continue;
      const includesOtherProduct = containsCenter(product.rect, other.rect) ||
        (product.cover === true && containsCenter(product.coverRect ?? product.rect, other.rect));
      assert(!includesOtherProduct,
        `Crop includes another product center on ${page.id} / ${product.itemId} / ${other.itemId}`);
    }
  }
}

export function checkCoverServing(crop, id) {
  if (Object.hasOwn(crop, "coverServing")) {
    const { coverServing } = crop;
    assert(crop.cover === true && typeof coverServing === "string" && coverServing.trim() === coverServing &&
      coverServing.length > 0 && coverServing.length <= 16, `Invalid serving label for ${id}`);
  }
}

// Bind the reviewed image to the fields that identify and display each crop.
export function menuSheetReviewDigest(page) {
  const crops = page.products.map(({ itemId, label, rect, target, cover, coverRect, coverServing }) =>
    [itemId, label, rect, target ?? null, cover === true, coverRect ?? null, coverServing ?? null]);
  const evidence = [page.id, page.brand, page.title, page.credit, page.kind, page.scene,
    page.sha256, page.width, page.height, crops];
  return createHash("sha256").update(JSON.stringify(evidence)).digest("hex");
}

export function checkMenuSheetReview(page, expected) {
  assert.equal(menuSheetReviewDigest(page), expected,
    `Menu sheet ${page.id} differs from the visual review. Check the labels and crops against the original image before updating menu-sheet-reviews.json.`);
}

assert(Array.isArray(pages) && pages.length > 0, "The menu gallery has no pages");
const files = new Set(readdirSync(directory));
const presentScenes = new Set();
const hashes = new Set();
const matchedProducts = new Set();
const coverProducts = new Set();
let crops = 0;
let menuRows = 0;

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
  assert.equal(hash, page.sha256, `Source image changed for ${page.id}; review its product coordinates`);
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
    const id = `${page.id} / ${crop.itemId}`;
    checkRectangle(crop.rect, id);
    checkProductTarget(crop, page, item);
    checkCoverServing(crop, id);
    if (crop.target === "menuRow") menuRows += 1;
    if (Object.hasOwn(crop, "cover")) assert.equal(typeof crop.cover, "boolean", `Invalid cover flag for ${id}`);
    if (Object.hasOwn(crop, "coverRect")) {
      assert.equal(crop.cover, true, `Cover rectangle is not enabled for ${id}`);
      checkRectangle(crop.coverRect, `${id} cover`);
    }
    if (crop.cover === true) {
      assert(!coverProducts.has(crop.itemId), `Multiple covers for ${crop.itemId}`);
      const cover = crop.coverRect ?? crop.rect;
      const [, , w, h] = cover;
      assert(Math.round(w * width) >= 160 && Math.round(h * height) >= 210, `Cover is too small for ${id}`);
      assert(containsCenter(cover, crop.rect), `Cover does not contain the linked product center for ${id}`);
      coverProducts.add(crop.itemId);
    }
    matchedProducts.add(crop.itemId);
    crops += 1;
  }
  checkProductSeparation(page);
  checkMenuSheetReview(page, reviews.get(page.id));
  reviews.delete(page.id);
}
assert.equal(files.size, 0, `Unlisted menu sheets: ${[...files].join(", ")}`);
assert.equal(reviews.size, 0, `Unknown menu sheet reviews: ${[...reviews.keys()].join(", ")}`);
assert.deepEqual(presentScenes, scenes, "Both food and drink must have gallery pages");
console.log(`${pages.length} menu sheets, ${crops} links for ${matchedProducts.size} products (${menuRows} menu rows), and ${coverProducts.size} cover crops passed validation.`);
