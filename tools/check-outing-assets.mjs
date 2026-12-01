import assert from "node:assert/strict";
import { createHash } from "node:crypto";
import { readFileSync, readdirSync } from "node:fs";

const assets = new URL("../app/src/main/assets/", import.meta.url);
const readJson = (file) => JSON.parse(readFileSync(new URL(file, assets), "utf8"));
const { items } = readJson("content.json");
const guides = readJson("outing-guides.json");
const weekend = items.filter((item) => item.scene === "WEEKEND");
const files = new Set(readdirSync(new URL("outing-photos/", assets)));
const assetHashes = new Set();
const seenSources = new Set();

assert.deepEqual(Object.keys(guides).sort(), weekend.map(({ id }) => id).sort(), "Weekend items and guides differ");
for (const item of weekend) {
  const guide = guides[item.id];
  const photos = [...(guide.photo ? [guide.photo] : []), ...(guide.photos ?? [])];
  if (item.city) {
    assert(item.placeName && item.district && item.mapKeyword && item.sourceUrl && item.verifiedOn, item.id);
    assert(guide.intro && guide.transport && guide.links.length, item.id);
  }
  for (const photo of photos) {
    const { asset, source, licenseUrl } = photo;
    assert(/^[a-z_]+\.jpg$/.test(asset) && files.delete(asset), `Missing or repeated photo: ${asset}`);
    assert(photo.caption && photo.originalTitle && photo.author && photo.license, `Incomplete photo credit: ${asset}`);
    for (const url of [source, licenseUrl]) {
      assert.equal(new URL(url).protocol, "https:", `Invalid credit link: ${asset}`);
    }
    const identity = decodeURIComponent(new URL(source).href);
    assert(!seenSources.has(identity), `Repeated photo source: ${asset}`);
    seenSources.add(identity);
    const bytes = readFileSync(new URL(`outing-photos/${asset}`, assets));
    assert(bytes.length > 15_000 && bytes.readUInt16BE() === 0xffd8 && bytes.readUInt16BE(bytes.length - 2) === 0xffd9,
      `Invalid or incomplete JPEG: ${asset}`);
    const hash = createHash("sha256").update(bytes).digest("hex");
    assert(!assetHashes.has(hash), `Repeated image bytes: ${asset}`);
    assetHashes.add(hash);
  }
}
assert.equal(files.size, 0, `Photos without credits: ${[...files].join(", ")}`);
console.log(`${weekend.filter(({ city }) => city).length} places and ${assetHashes.size} credited photos passed validation.`);
