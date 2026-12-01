import assert from "node:assert/strict";
import { createHash } from "node:crypto";
import { readFile } from "node:fs/promises";
import test from "node:test";
import { retiredBrands, sources } from "./chain-menu-sources.mjs";
import { readPinnedPrice, readReport } from "./refresh-chain-menu.mjs";

test("a documented historical price stays tied to the verified archive", () => {
  const verified = Buffer.from("price sheet for the original serving");
  const source = {
    title: "试验菜（100克）",
    evidenceSha256: createHash("sha256").update(verified).digest("hex"),
    evidencePrice: "37.50",
  };
  assert.deepEqual(readPinnedPrice(verified, source), { title: source.title, priceFen: 3750 });
  assert.throws(() => readPinnedPrice(Buffer.from("different price sheet"), source), /需要重新核对/);
});

test("the price parser requires the registered serving and a unique posted price", () => {
  const source = sources.find(({ id }) => id === "chain_dominos_snowball_margherita_nine");
  const card = "<h1>达美乐 雪球芝士玛格丽特比萨 9寸</h1>店铺【雪球芝士玛格丽特比萨】售价35元，券后22.80元";
  assert.deepEqual(readReport(card, source), { title: source.title, priceFen: 3500 });
  assert.throws(() => readReport(card.replace("9寸", "12寸"), source), /规格或来源/);
  assert.throws(() => readReport(card + card, source), /唯一/);
});

test("retired restaurant brands stay out of the source registry and bundled catalog", async () => {
  const catalog = JSON.parse(await readFile(new URL("../app/src/main/assets/chain-menu.json", import.meta.url), "utf8"));
  for (const item of [...sources, ...catalog.items]) assert.equal(retiredBrands.has(item.brand), false);
});

test("all new archived sample prices identify a serving and remain historical in the app catalog", async () => {
  const catalog = JSON.parse(await readFile(new URL("../app/src/main/assets/chain-menu.json", import.meta.url), "utf8"));
  const wanted = new Map([["塔斯汀", 7], ["达美乐", 5], ["海底捞", 6]]);
  for (const [brand, count] of wanted) {
    const records = catalog.items.filter((item) => item.brand === brand);
    assert.equal(records.length, count, brand);
    for (const item of records) {
      assert.equal(item.priceHistorical, true, item.id);
      assert.ok(Number.isSafeInteger(item.menuPriceFen) && item.menuPriceFen > 0);
      assert.match(item.menuLabel, /202[56].*中国大陆/);
      const source = sources.find(({ id }) => id === item.id);
      assert.equal(source.sourceUrl, item.sourceUrl);
      assert.equal(source.priceHistorical, true);
    }
  }
});
