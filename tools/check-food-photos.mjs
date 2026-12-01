import assert from "node:assert/strict";
import { createHash } from "node:crypto";
import { existsSync, readdirSync, readFileSync } from "node:fs";

const assets = new URL("../app/src/main/assets/", import.meta.url);
const ui = new URL("../app/src/main/java/com/trysomethingdifferent/app/ui/FoodFeedCover.kt", import.meta.url);
const credits = JSON.parse(readFileSync(new URL("food-photo-credits.json", assets), "utf8"));
const pictures = readFileSync(ui, "utf8").match(/enum class FoodPicture[^\n]+\{([\s\S]*?)\n\}/)?.[1] ?? "";
const keys = [...pictures.matchAll(/^\s*[A-Z_]+\("([a-z_]+)"(?:, exactProduct = true)?\),?$/gm)].map(([, key]) => key);
const files = readdirSync(new URL("food-photos/", assets));
const allowedLicenses = new Map([
  ["CC0 1.0", "https://creativecommons.org/publicdomain/zero/1.0/"],
  ["CC BY 2.0", "https://creativecommons.org/licenses/by/2.0/"],
  ["CC BY 4.0", "https://creativecommons.org/licenses/by/4.0/"],
  ["CC BY-SA 2.0", "https://creativecommons.org/licenses/by-sa/2.0/"],
  ["CC BY-SA 3.0", "https://creativecommons.org/licenses/by-sa/3.0/"],
  ["CC BY-SA 4.0", "https://creativecommons.org/licenses/by-sa/4.0/"],
  ["公有领域", "https://creativecommons.org/publicdomain/mark/1.0/"],
]);

assert(keys.length > 0, "No food photo mappings");
assert(!existsSync(new URL("food-covers.jpg", assets)), "Old generated photo atlas is still bundled");
assert.deepEqual(Object.keys(credits).sort(), keys.sort(), "Food credit index and picture mappings differ");
assert.deepEqual(files.sort(), keys.map((key) => key + ".jpg").sort(), "Food photo files and index differ");
const sources = new Set();
const hashes = new Set();

for (const [key, credit] of Object.entries(credits)) {
  const name = "food-photos/" + key + ".jpg";
  for (const field of ["subject", "originalTitle", "author", "sourceUrl", "license", "licenseUrl"]) {
    assert.equal(typeof credit[field], "string", name + " " + field);
    assert(credit[field].trim().length > 0, name + " " + field);
  }
  assert.equal(credit.licenseUrl, allowedLicenses.get(credit.license), "Unsupported or mismatched license for " + name);
  const url = new URL(credit.sourceUrl);
  assert.equal(url.origin, "https://commons.wikimedia.org", "Missing primary source for " + name);
  assert.equal(decodeURIComponent(url.pathname).replaceAll("_", " "), "/wiki/File:" + credit.originalTitle,
    "Source title mismatch for " + name);
  assert(!sources.has(url.href), "Repeated source for " + name);
  sources.add(url.href);

  const bytes = readFileSync(new URL(name, assets));
  assert(bytes.length >= 12_000 && bytes.length <= 300_000 &&
    bytes.readUInt16BE(0) === 0xffd8 && bytes.readUInt16BE(bytes.length - 2) === 0xffd9,
  "Invalid or oversized JPEG for " + name);
  const hash = createHash("sha256").update(bytes).digest("hex");
  assert(!hashes.has(hash), "Repeated JPEG bytes for " + name);
  hashes.add(hash);
}

const featuredIndex = new URL("featured-food-photos.json", assets);
const publicHttps = (value) => {
  if (typeof value !== "string" || /\s/.test(value)) return false;
  try {
    const url = new URL(value);
    return url.protocol === "https:" && !url.username && !url.password && !url.hash && !url.port &&
      url.hostname.includes(".") && /[a-z]$/i.test(url.hostname) && !/\.(?:localhost|local)$/i.test(url.hostname);
  } catch {
    return false;
  }
};
if (existsSync(featuredIndex)) {
  const featuredPhotos = JSON.parse(readFileSync(featuredIndex, "utf8"));
  const catalogIds = new Set(["chain-menu.json", "dining-deals.json"].flatMap((name) =>
    JSON.parse(readFileSync(new URL(name, assets), "utf8")).items.map(({ id }) => id)));
  const featuredSources = new Set(["抖音", "小红书", "品牌官网"]);
  assert(Array.isArray(featuredPhotos), "Featured food photos must be an array");
  for (const [index, photo] of featuredPhotos.entries()) {
    const label = `featured-food-photos.json entry ${index + 1}`;
    assert(photo && typeof photo === "object", `Invalid record in ${label}`);
    assert(Array.isArray(photo.itemIds) && photo.itemIds.length > 0 && photo.itemIds.every((id) => catalogIds.has(id)),
      `Missing or unknown menu ID in ${label}`);
    assert(featuredSources.has(photo.source), `Unknown photo source in ${label}`);
    for (const field of ["subject", "author"]) {
      assert(typeof photo[field] === "string" && photo[field].trim().length > 0, `Missing ${field} in ${label}`);
    }
    assert(publicHttps(photo.sourceUrl) && publicHttps(photo.imageUrl), `Expected public HTTPS links in ${label}`);
  }
  console.log(`${featuredPhotos.length} exact food photo entries have valid menu IDs and source links.`);
}

console.log(`${files.length} offline food photos have unique files, mappings, and valid attribution.`);

await import("./check-menu-sheets.mjs");
