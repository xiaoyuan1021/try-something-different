import assert from "node:assert/strict";
import { createHash } from "node:crypto";
import { readFileSync, readdirSync } from "node:fs";
import { jpegDimensions } from "./check-menu-sheets.mjs";

const assets = new URL("../app/src/main/assets/", import.meta.url);
const directory = new URL("verified-food-photos/", assets);
const menu = JSON.parse(readFileSync(new URL("chain-menu.json", assets), "utf8"));
const items = new Map(menu.items.map((item) => [item.id, item]));
const { photos } = JSON.parse(readFileSync(new URL("verified-food-photos.json", assets), "utf8"));
assert(Array.isArray(photos) && photos.length > 0, "No verified product photos in the manifest");

const ids = new Set();
const files = new Set();
const photographs = new Set();
const hashes = new Set();
for (const photo of photos) {
  const { sourceKey, itemId, title, brand, displayServing, serving, asset, sourceUrl, originalUrl,
    photoTitle, author, license, licenseUrl, changes, sha256 } = photo;
  assert(/^[a-z][a-z0-9_]+$/.test(sourceKey), `Unsafe photo key: ${sourceKey}`);
  assert.equal(asset, `verified-food-photos/${sourceKey}.jpg`);
  assert(!ids.has(itemId) && !files.has(asset) && !photographs.has(sourceUrl) && !hashes.has(sha256),
    `Duplicate product, source, path or bytes: ${itemId}`);
  const item = items.get(itemId);
  assert.equal(item?.title, title, `Product name mismatch: ${itemId}`);
  assert.equal(item?.brand, brand, `Product brand mismatch: ${itemId}`);
  for (const field of [title, brand, serving, photoTitle, author, changes]) {
    assert(typeof field === "string" && field.trim().length > 0, `Missing photo credit or specification: ${itemId}`);
  }
  assert(typeof displayServing === "string" && displayServing.length <= 16 &&
    serving.startsWith(displayServing) && displayServing.trim().length > 0,
    `Missing or inconsistent on-card photo serving: ${itemId}`);
  const source = new URL(sourceUrl);
  const original = new URL(originalUrl);
  assert.equal(source.origin, "https://commons.wikimedia.org");
  assert.match(source.pathname, /^\/wiki\/File:.+\.jpe?g$/i);
  assert.equal(original.origin, "https://upload.wikimedia.org");
  assert.match(original.pathname, /^\/wikipedia\/commons\/[a-f0-9]\/[a-f0-9]{2}\/[^/]+\.jpe?g$/i);
  for (const url of [source, original]) assert(!url.username && !url.password && !url.search && !url.hash);
  assert.equal(decodeURIComponent(source.pathname.slice("/wiki/File:".length)),
    decodeURIComponent(original.pathname.split("/").at(-1)), `Original file mismatches its license page: ${itemId}`);
  const cc = /^CC BY(-SA)? ([234]\.0)$/.exec(license);
  assert(cc, `Unsupported photo license: ${license}`);
  assert.equal(licenseUrl, `https://creativecommons.org/licenses/by${cc[1] ? "-sa" : ""}/${cc[2]}/`);
  const bytes = readFileSync(new URL(asset, assets));
  const [width, height] = jpegDimensions(bytes, itemId);
  assert(width > 0 && height > 0 && width * height <= 4_000_000 && bytes.length <= 500_000,
    `Photo must remain suitable for offline app display: ${itemId}`);
  assert.equal(sha256, createHash("sha256").update(bytes).digest("hex"), `Photo hash mismatch: ${itemId}`);
  ids.add(itemId);
  files.add(asset);
  photographs.add(sourceUrl);
  hashes.add(sha256);
}
assert.deepEqual(new Set(readdirSync(directory).map((name) => `verified-food-photos/${name}`)), files,
  "Verified photo files and manifest differ");
console.log(`${photos.length} independently licensed product photos passed exact matching, attribution and byte checks.`);
