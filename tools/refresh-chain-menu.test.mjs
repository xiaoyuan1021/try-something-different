import assert from "node:assert/strict";
import { createHash } from "node:crypto";
import { readFile } from "node:fs/promises";
import test from "node:test";
import { retiredBrands, sources } from "./chain-menu-sources.mjs";
import {
  checkCoverServing, checkMenuSheetReview, checkProductSeparation, checkProductTarget, menuSheetReviewDigest,
} from "./check-menu-sheets.mjs";
import { readListedDish, readMenuSheet, readPinnedPrice, readReport, readStoreMenu, readTea } from "./refresh-chain-menu.mjs";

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

test("every menu-sheet listing links to its product on the reviewed original", async () => {
  const assets = new URL("../app/src/main/assets/", import.meta.url);
  const pages = JSON.parse(await readFile(new URL("menu-sheets.json", assets), "utf8"));
  const catalog = JSON.parse(await readFile(new URL("chain-menu.json", assets), "utf8"));
  const items = new Map(catalog.items.map((item) => [item.id, item]));
  const originals = new Map(pages.map((page) => [page.id, page]));
  for (const source of sources.filter(({ parser }) => parser === "menuSheet")) {
    const page = originals.get(source.evidenceAsset);
    assert.equal(page?.sha256, source.evidenceSha256, source.id);
    assert.equal(page.brand, source.brand, source.id);
    assert.equal(page.products.filter(({ itemId }) => itemId === source.id).length, 1, source.id);
    const item = items.get(source.id);
    assert.ok(item, source.id);
    assert.equal(item.title, source.title, source.id);
    assert.equal(item.sourceUrl, source.sourceUrl, source.id);
    assert.equal(item.category, source.category, source.id);
    assert.deepEqual([item.menuPriceFen, item.minPrice, item.maxPrice], [null, null, null], source.id);
  }
});

test("store menu rows require an exact title and cannot supply a cover", async () => {
  const assets = new URL("../app/src/main/assets/", import.meta.url);
  const pages = JSON.parse(await readFile(new URL("menu-sheets.json", assets), "utf8"));
  const catalog = JSON.parse(await readFile(new URL("chain-menu.json", assets), "utf8"));
  const cases = [
    ["chabaidao-menu", "chain_chabaidao_mango_pomelo"],
    ["yeye-menu", "chain_grandpa_fresh_strawberry_rice_brew"],
  ];
  for (const [pageId, id] of cases) {
    const page = pages.find(({ id }) => id === pageId);
    const item = catalog.items.find((item) => item.id === id);
    const product = page.products.find(({ itemId }) => itemId === id);
    assert.equal(product.target, "menuRow");
    assert.doesNotThrow(() => checkProductTarget(product, page, item));
    assert.throws(() => checkProductTarget(product, { ...page, kind: "图鉴" }, item), /store price list/);
    assert.throws(() => checkProductTarget({ ...product, label: `${item.title}（大杯）` }, page, item), /title does not match/);
    assert.throws(() => checkProductTarget({ ...product, cover: true }, page, item), /cannot be a cover/);
    assert.throws(() => checkProductTarget({ ...product, coverRect: product.rect }, page, item), /cannot be a cover/);
    assert.throws(() => checkProductTarget({ ...product, target: "unknown" }, page, item), /Unknown product target/);
  }
});

test("every product crop requires an exact title", () => {
  const page = { id: "shaxian-01", kind: "图鉴" };
  const crop = { itemId: "chain_shaxian_noodles", label: "花生酱拌面" };
  assert.throws(() => checkProductTarget(crop, page, { title: "飘香拌面" }), /crop title does not match/);
});

test("a product crop cannot cover the center of a neighboring product", () => {
  const first = { itemId: "first", rect: [0.1, 0.2, 0.2, 0.2] };
  const second = { itemId: "second", rect: [0.35, 0.2, 0.2, 0.2] };
  const page = { id: "two-products", products: [first, second] };
  assert.doesNotThrow(() => checkProductSeparation(page));

  const overlappingCover = { ...first, cover: true, coverRect: [0.05, 0.15, 0.5, 0.3] };
  assert.throws(() => checkProductSeparation({ ...page, products: [overlappingCover, second] }),
    /another product center/);

  const duplicatedDetail = { ...first, rect: second.rect };
  assert.throws(() => checkProductSeparation({ ...page, products: [duplicatedDetail, second] }),
    /another product center/);
});

test("a serving label belongs to an enabled cover and must fit on the card", () => {
  assert.doesNotThrow(() => checkCoverServing({ cover: true, coverServing: "大杯" }, "product"));
  assert.throws(() => checkCoverServing({ coverServing: "大杯" }, "product"), /Invalid serving label/);
  assert.throws(() => checkCoverServing({ cover: true, coverServing: " " }, "product"), /Invalid serving label/);
  assert.throws(() => checkCoverServing({ cover: true, coverServing: "大".repeat(17) }, "product"), /Invalid serving label/);
});

test("visual review binds source bytes, product assignments, and both crop coordinates", async () => {
  const assets = new URL("../app/src/main/assets/", import.meta.url);
  const pages = JSON.parse(await readFile(new URL("menu-sheets.json", assets), "utf8"));
  const page = pages.find(({ id }) => id === "guming");
  const expected = menuSheetReviewDigest(page);
  assert.doesNotThrow(() => checkMenuSheetReview(page, expected));

  const [first, second] = page.products;
  const changes = [
    { ...page, sha256: "0".repeat(64) },
    { ...page, products: [{ ...first, rect: second.rect }, ...page.products.slice(1)] },
    { ...page, products: [{ ...first, coverRect: second.coverRect }, ...page.products.slice(1)] },
    { ...page, products: [{ ...first, itemId: second.itemId, label: second.label }, ...page.products.slice(1)] },
    { ...page, products: [{ ...first, cover: false }, ...page.products.slice(1)] },
    { ...page, products: [{ ...first, coverServing: "大杯" }, ...page.products.slice(1)] },
  ];
  for (const changed of changes) {
    assert.throws(() => checkMenuSheetReview(changed, expected), /differs from the visual review/);
  }
});

test("the lemon sparkling Americano uses the brand announcement with its full one-liter product name", async () => {
  const assets = new URL("../app/src/main/assets/", import.meta.url);
  const catalog = JSON.parse(await readFile(new URL("chain-menu.json", assets), "utf8"));
  const pages = JSON.parse(await readFile(new URL("menu-sheets.json", assets), "utf8"));
  const id = "chain_chabaidao_lemon_sparkling_americano_liter";
  const [source, ...duplicates] = sources.filter((candidate) => candidate.id === id);
  const item = catalog.items.find((candidate) => candidate.id === id);
  assert.equal(duplicates.length, 0);
  assert.ok(catalog.version > 16, "existing installs need to import the corrected listing source");
  assert.equal(source.parser, "listed");
  assert.equal(item.sourceUrl, "https://www.sina.cn/news/detail/5285446947967394.html");
  assert.equal(item.sourceUrl, source.sourceUrl);
  assert.equal(item.verifiedOn, source.observedOn);
  assert.deepEqual([item.menuPriceFen, item.minPrice, item.maxPrice], [null, null, null]);
  assert.ok(!pages.some((page) => page.products.some((product) => product.itemId === id)));

  const announcement = "<p>微博认证：茶百道官方微博</p><p>新品包含1升柠没事气泡美式</p>";
  assert.deepEqual(readListedDish(announcement, source), { title: item.title, priceFen: null });
  assert.throws(() => readListedDish(announcement.replace("升柠", "升"), source), /缺少对应菜品/);
  assert.throws(() => readListedDish(announcement.replace("官方微博", "用户"), source), /公开商品供应条件变更/);
});

test("Shaxian sheets expand the offline menu without turning image text into a price", async () => {
  const catalog = JSON.parse(await readFile(new URL("../app/src/main/assets/chain-menu.json", import.meta.url), "utf8"));
  assert.ok(catalog.version > 12, "existing installs need to import the new sheet dishes");
  const expectedByPage = {
    "shaxian-01": ["美味净云吞", "花生酱拌面", "鸡蛋面", "鸡腿面", "鸭腿面", "辣子鸡米饭", "宫保鸡丁米饭", "牛腩饭"],
    "shaxian-02": ["红烧猪脚饭", "老北京炸酱面", "小笼包", "酸辣粉", "梅菜扣肉饭", "啤酒鸭米饭"],
    "shaxian-03": ["蛋炒米粉", "蒸饺", "蛋炒河粉", "香拌云吞", "红烧排骨饭", "猪肚汤面", "猪心汤面", "乌鸡面"],
  };
  const registered = sources.filter(({ brand, parser }) => brand === "沙县小吃" && parser === "menuSheet");
  const stored = new Map(catalog.items.filter(({ brand }) => brand === "沙县小吃").map((item) => [item.id, item]));
  assert.deepEqual([...new Set(registered.map(({ evidenceAsset }) => evidenceAsset))], Object.keys(expectedByPage));
  for (const [page, titles] of Object.entries(expectedByPage)) {
    const image = await readFile(new URL(`../app/src/main/assets/menu-sheets/${page}.jpg`, import.meta.url));
    const pageSources = registered.filter(({ evidenceAsset }) => evidenceAsset === page);
    assert.deepEqual(pageSources.map(({ title }) => title), titles);
    for (const source of pageSources) {
      assert.deepEqual(readMenuSheet(image, source), { title: source.title, priceFen: null });
      const item = stored.get(source.id);
      assert.equal(item.title, source.title);
      assert.equal(item.category, "MEAL");
      assert.equal(item.sourceUrl, source.sourceUrl);
      assert.match(item.sourceUrl, new RegExp(`/menu-sheets/${page}\\.jpg$`));
      assert.deepEqual([item.menuPriceFen, item.minPrice, item.maxPrice], [null, null, null]);
      assert.match(item.menuLabel, /用户提供的沙县小吃菜单图鉴.*门店现价待核对/);
      assert.doesNotMatch(JSON.stringify(item), /kcal|热量值/i);
    }
    assert.throws(() => readMenuSheet(Buffer.from("replaced image"), pageSources[0]), /重新核对品名/);
  }
  for (const id of ["duck_leg_rice", "chicken_leg_rice", "pork_cutlet_rice", "egg_fried_rice", "leaf_dumplings"]) {
    assert.ok(stored.has("chain_shaxian_" + id), id);
  }
});

test("Molly menu-sheet drinks stay in their own drink filters", async () => {
  const catalog = JSON.parse(await readFile(new URL("../app/src/main/assets/chain-menu.json", import.meta.url), "utf8"));
  const molly = catalog.items.filter(({ brand }) => brand === "茉莉奶白");
  const byId = new Map(molly.map((item) => [item.id, item]));
  const registered = sources.filter(({ brand, parser }) => brand === "茉莉奶白" && parser === "menuSheet");
  assert.ok(molly.length >= 32);
  assert.equal(registered.length, 20);
  const counts = { MILK_TEA: 0, FRUIT_TEA: 0, PURE_TEA: 0 };
  const images = new Map();
  for (const source of registered) {
    if (!images.has(source.evidenceAsset)) {
      images.set(source.evidenceAsset, await readFile(new URL(
        `../app/src/main/assets/menu-sheets/${source.evidenceAsset}.jpg`, import.meta.url,
      )));
    }
    assert.deepEqual(readMenuSheet(images.get(source.evidenceAsset), source), { title: source.title, priceFen: null });
    const stored = byId.get(source.id);
    assert.ok(Object.hasOwn(counts, stored.category), source.id);
    counts[stored.category]++;
    assert.equal(stored.category, source.category);
    assert.equal(stored.sourceUrl, source.sourceUrl);
    assert.deepEqual([stored.menuPriceFen, stored.minPrice, stored.maxPrice], [null, null, null]);
  }
  assert.equal(byId.get("chain_molly_jasmine_coconut_iced_tea").category, "FRUIT_TEA");
  assert.deepEqual(counts, { MILK_TEA: 10, FRUIT_TEA: 9, PURE_TEA: 1 });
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

test("each of the original food and tea brands keeps a usable bundled menu", async () => {
  const catalog = JSON.parse(await readFile(new URL("../app/src/main/assets/chain-menu.json", import.meta.url), "utf8"));
  const counts = new Map();
  for (const { brand, category } of catalog.items) {
    if (category !== "COFFEE") counts.set(brand, (counts.get(brand) ?? 0) + 1);
  }
  assert.equal(counts.size, 28);
  for (const [brand, count] of counts) assert.ok(count >= 7, `${brand} only has ${count} entries`);
});

test("coffee has separate verified source records and Grandpa's milk tea stays selectable", async () => {
  const catalog = JSON.parse(await readFile(new URL("../app/src/main/assets/chain-menu.json", import.meta.url), "utf8"));
  const coffee = catalog.items.filter(({ category }) => category === "COFFEE");
  const minimums = new Map([["瑞幸咖啡", 10], ["库迪咖啡", 5], ["幸运咖", 4], ["星巴克", 10]]);
  const registered = new Map(sources.filter(({ category }) => category === "COFFEE").map((source) => [source.id, source]));
  assert.ok(catalog.version > 10, "existing clients need to import the new catalog");
  assert.deepEqual(new Set(coffee.map(({ id }) => id)), new Set(registered.keys()));
  for (const [brand, count] of minimums) {
    const items = catalog.items.filter((item) => item.brand === brand);
    assert.ok(items.length >= count, brand);
    for (const item of items) {
      assert.equal(item.category, "COFFEE", item.id);
      assert.equal(item.sourceUrl, registered.get(item.id).sourceUrl, item.id);
      if (registered.get(item.id).parser === "listed") {
        assert.equal(item.menuPriceFen, null, item.id);
        assert.equal(item.minPrice, null, item.id);
        assert.equal(item.maxPrice, null, item.id);
        assert.match(item.menuLabel, /门店现价待查/);
      }
    }
  }
  assert.ok(catalog.items.some(({ brand, category, title }) =>
    brand === "爷爷不泡茶" && category === "MILK_TEA" && title === "塞外玫瑰烤奶"));
});

test("Starbucks listings match mainland product names, URLs and serving details", async () => {
  const catalog = JSON.parse(await readFile(new URL("../app/src/main/assets/chain-menu.json", import.meta.url), "utf8"));
  const starbucks = new Map(catalog.items.filter(({ brand }) => brand === "星巴克").map((item) => [item.id, item]));
  assert.ok(catalog.version > 11, "installed catalogs must import the Starbucks records");
  const espresso = [
    ["caffe-americano", "美式咖啡", "热饮或冰饮"],
    ["caffe-latte", "拿铁", "热饮或冰饮"],
    ["flat-white", "馥芮白", "杯型待核对"],
    ["cappuccino", "卡布奇诺", "热饮或冰饮"],
    ["caramel-macchiato", "焦糖玛奇朵", "热饮或冰饮"],
    ["caffe-mocha", "摩卡", "热饮或冰饮"],
    ["espresso", "浓缩咖啡", "杯型待核对"],
    ["hazelnut-flavored-latte", "榛果风味拿铁", "热饮或冰饮"],
    ["vanilla-flavored-latte", "香草风味拿铁", "热饮或冰饮"],
  ];
  const base = "https://www.starbucks.com.cn/menu/beverages/";
  for (const [slug, title, serving] of espresso) {
    const item = starbucks.get("chain_starbucks_" + slug.replaceAll("-", "_"));
    assert.equal(item.title, title);
    assert.equal(item.sourceUrl, base + "espresso/" + slug + "/");
    assert.ok(item.menuLabel.includes(" · " + serving + " · "), item.id);
  }
  const coldBrew = starbucks.get("chain_starbucks_cold_brew");
  assert.equal(coldBrew.title, "冷萃冰咖啡");
  assert.equal(coldBrew.sourceUrl, base + "cold-brew/");
  assert.match(coldBrew.menuLabel, /冰饮 · 中国大陆限量供应/);
});

test("a product in a recommendation sidebar cannot verify a Starbucks listing", () => {
  const americano = sources.find(({ id }) => id === "chain_starbucks_caffe_americano");
  const matching = "<h1 class='display-1'>美式咖啡（热/冷）</h1>";
  assert.deepEqual(readListedDish(matching, americano), { title: "美式咖啡", priceFen: null });
  assert.throws(() => readListedDish("<h1>拿铁</h1><p>美式咖啡（热/冷）</p>", americano), /商品主标题/);
  assert.throws(() => readListedDish(matching.replace("热/冷", "热饮"), americano), /规格变更/);

  const coldBrew = sources.find(({ id }) => id === "chain_starbucks_cold_brew");
  assert.equal(readListedDish("<h3>冷萃冰咖啡</h3><p>全国门店限量供应中</p>", coldBrew).priceFen, null);
  assert.throws(() => readListedDish("<h3>冷萃冰咖啡</h3>", coldBrew), /供应条件变更/);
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
