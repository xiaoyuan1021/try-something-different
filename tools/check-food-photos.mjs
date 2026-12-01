import assert from "node:assert/strict";
import "./check-verified-food-photos.mjs";
import { existsSync, readFileSync, readdirSync } from "node:fs";
import { jpegDimensions } from "./check-menu-sheets.mjs";

const assets = new URL("../app/src/main/assets/", import.meta.url);
const atlas = readFileSync(new URL("food-covers.jpg", assets));
const [width, height] = jpegDimensions(atlas, "food-covers.jpg");
assert(width >= 4 && height >= 3, "The food illustration atlas needs four columns and three rows");

for (const obsolete of ["food-photo-credits.json", "featured-food-photos.json"]) {
  assert(!existsSync(new URL(obsolete, assets)), `Old recommendation photo manifest is still bundled: ${obsolete}`);
}
const oldPhotos = new URL("food-photos/", assets);
if (existsSync(oldPhotos)) {
  assert.equal(readdirSync(oldPhotos).length, 0, "Old recommendation photos are still bundled");
}
console.log(`The offline food illustration atlas (${width}×${height}) passed validation.`);
