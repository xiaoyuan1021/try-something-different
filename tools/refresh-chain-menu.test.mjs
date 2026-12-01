import assert from "node:assert/strict";
import { createHash } from "node:crypto";
import { readFile } from "node:fs/promises";
import test from "node:test";
import { retiredBrands, sources } from "./chain-menu-sources.mjs";
import { readPinnedPrice, readReport, readStoreMenu, readTea } from "./refresh-chain-menu.mjs";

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

test("each supported food and tea brand has a usable bundled menu", async () => {
  const catalog = JSON.parse(await readFile(new URL("../app/src/main/assets/chain-menu.json", import.meta.url), "utf8"));
  const counts = new Map();
  for (const item of catalog.items) counts.set(item.brand, (counts.get(item.brand) ?? 0) + 1);
  assert.equal(counts.size, 28);
  for (const [brand, count] of counts) assert.ok(count >= 7, `${brand} only has ${count} entries`);
});

test("archived restaurant prices retain the source and do not count as current prices", async () => {
  const catalog = JSON.parse(await readFile(new URL("../app/src/main/assets/chain-menu.json", import.meta.url), "utf8"));
  const wanted = new Map([["塔斯汀", 7], ["达美乐", 5], ["海底捞", 6]]);
  for (const [brand, count] of wanted) {
    const records = catalog.items.filter((item) => item.brand === brand && item.priceHistorical);
    assert.ok(records.length >= count, brand);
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

test("store menu reports one exact item at one verified location and observation date", () => {
  const source = sources.find(({ id }) => id === "chain_kfc_hot_wings_two");
  const row = "<tr><td>二块香辣鸡翅</td><td>¥13.50</td></tr>";
  const store = "<h1>肯德基 上海浦东郭守敬路498号6幢一层</h1><h2>含价格的完整菜单</h2>";
  const menu = store + "<p>自取价格来自KFC应用，核查于2026-12-01</p><table>" + row + "</table>";
  const fresh = readStoreMenu(menu, source, "2026-12-01");
  assert.deepEqual(fresh, { title: source.title, priceFen: 1350, observedOn: "2026-12-01", priceHistorical: false });
  assert.equal(readStoreMenu(menu, source, "2027-01-01").priceHistorical, true);
  assert.throws(() => readStoreMenu(menu, source, "2026-11-30"), /报价日期/);
  assert.throws(() => readStoreMenu(menu.replace("2026-12-01", "2026-02-30"), source, "2026-12-01"), /报价日期/);
  assert.throws(() => readStoreMenu(menu.replace("498号", "501号"), source, "2026-12-01"), /门店标题/);
  assert.throws(() => readStoreMenu(menu.replace("二块", "四块"), source, "2026-12-01"), /唯一人民币价目/);
  assert.throws(() => readStoreMenu(menu.replace(row, row + row), source, "2026-12-01"), /唯一人民币价目/);
});

test("drink price only states source serving when a volume is available", () => {
  const url = "https://www.nckfhsm.com/products/sample";
  const brand = "饮品示例";
  const label = "公开参考价 · 门店未指定";
  const product = {
    "@type": "Product",
    url,
    brand: { name: brand },
    name: "示例茶",
    offers: { price: 14, priceCurrency: "CNY", availability: "https://schema.org/InStock" },
  };
  const html = (description) => '<script type="application/ld+json">' + JSON.stringify({ ...product, description }) + "</script>";
  assert.equal(readTea(html("容量 500～650 mL"), url, brand, label).menuLabel, label + " · 参考容量 500–650 mL");
  assert.equal(readTea(html("无公开容量"), url, brand, label).menuLabel, label + " · 容量未列");
  assert.equal(readTea(html("容量 500 mL"), url, brand, label).priceFen, 1400);
  assert.throws(() => readTea(html("容量 500 mL"), url, "其他品牌", label), /品牌/);
});

test("bundled knife-shaved noodles and Shaxian dishes distinguish scoped samples and missing prices", async () => {
  const catalog = JSON.parse(await readFile(new URL("../app/src/main/assets/chain-menu.json", import.meta.url), "utf8"));
  const byId = new Map(catalog.items.map((item) => [item.id, item]));
  const noodles = byId.get("chain_lanzhou_beef_fried_knife_noodles");
  assert.equal(noodles.menuPriceFen, 1100);
  assert.equal(noodles.priceHistorical, true);
  assert.match(noodles.menuLabel, /江宁校区民族餐厅.*同类窗口.*街边门店售价待查/);
  for (const id of ["chain_shaxian_fried_noodles", "chain_shaxian_egg_fried_rice", "chain_shaxian_chicken_leg_rice"]) {
    const item = byId.get(id);
    assert.equal(item.brand, "沙县小吃");
    assert.equal(item.menuPriceFen, null);
    assert.match(item.menuLabel, /价待查/);
  }
  const chicken = byId.get("chain_shaxian_low_fat_chicken_leg_rice");
  assert.equal(chicken.menuPriceFen, 808);
  assert.equal(chicken.priceHistorical, true);
  assert.match(chicken.menuLabel, /杭州沙小龙.*京东外卖/);
});
