import assert from "node:assert/strict";
import "./check-menu-sheets.mjs";
import "./check-verified-food-photos.mjs";
import { existsSync, readdirSync } from "node:fs";

const assets = new URL("../app/src/main/assets/", import.meta.url);
for (const obsolete of ["food-covers.jpg", "food-photo-credits.json", "featured-food-photos.json"]) {
  assert(!existsSync(new URL(obsolete, assets)), `Obsolete food recommendation artwork is still bundled: ${obsolete}`);
}
const oldPhotos = new URL("food-photos/", assets);
if (existsSync(oldPhotos)) {
  assert.equal(readdirSync(oldPhotos).length, 0, "Old recommendation photos are still bundled");
}
