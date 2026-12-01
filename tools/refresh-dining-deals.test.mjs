import assert from "node:assert/strict";
import { mkdtemp, readFile, rm, rmdir, writeFile } from "node:fs/promises";
import { join } from "node:path";
import test from "node:test";
import { fileURLToPath } from "node:url";
import { readDiningQuote, runRefresh, validateCatalog } from "./refresh-dining-deals.mjs";

const item = {
  brand: "例子茶饮",
  sourceUrl: "https://www.shanyaohaicuo.cn/i/example",
  verifiedOn: "2026-11-29",
  quoteSource: { title: "大杯果茶3选1", imageUrl: "https://img.meituan.net/content/example.jpg" },
  deal: { platform: "MEITUAN", validUntil: "2026-12-31" },
};
const now = new Date("2026-12-01T05:30:00Z");
const exact = `
  <link href="${item.quoteSource.imageUrl}">
  <h1>${item.quoteSource.title}</h1><p>${item.brand} 团购 到店核销</p>
  <p>数据来自美团。</p><p>成交价 当前售价 ¥ 7.99</p>
  <p>到手价 叠加可用优惠后 ¥ <span>7</span><span>.</span><span>99</span></p>
  <p>优惠 暂无其他优惠，到手价即成交价。 判定依据 12月1日 12:10 的报价</p>
  <button>去美团领券</button>
`;
const bundled = {
  ...item, id: "dining_meituan_example", title: item.quoteSource.title, category: "FRUIT_TEA",
  menuPriceFen: 799, minPrice: 7, maxPrice: 8,
  deal: {
    ...item.deal, scope: "核对门店", contents: "3选1", restrictions: "仅会员",
    requiresMembership: true, periods: ["MORNING"], redeemBefore: "10:30",
  },
};
const catalog = (...items) => ({ version: 1, items });
const changed = exact.replace("当前售价 ¥ 7.99", "当前售价 ¥ 8.99").replace("<span>7</span>", "<span>8</span>");

test("reads the exact cents and date displayed for the registered offer", () => {
  assert.deepEqual(readDiningQuote(item, exact, now), {
    menuPriceFen: 799, minPrice: 7, maxPrice: 8, verifiedOn: "2026-12-01",
  });
});

test("rejects changed brand, variant, picture and third-party redirects", () => {
  for (const html of [
    exact.replace(item.brand, "另一家茶饮"),
    exact.replace(item.quoteSource.title, "小杯果茶3选1"),
    exact.replace("content/example.jpg", "content/replaced.jpg"),
  ]) assert.throws(() => readDiningQuote(item, html, now), /需要人工核对/);
  assert.throws(() => readDiningQuote({ ...item, sourceUrl: item.sourceUrl + "?affiliate=1" }, exact, now), /公开商品报价页/);
});

test("rejects expired, conditional, ambiguous and mismatched prices", () => {
  assert.throws(() => readDiningQuote(item, `${exact}<p>商品已下架</p>`, now), /已失效/);
  assert.throws(() => readDiningQuote(item, exact.replace("暂无其他优惠，到手价即成交价。", "需领平台券。"), now), /无额外门槛/);
  assert.throws(() => readDiningQuote(item, exact + exact, now), /唯一/);
  assert.throws(() => readDiningQuote(item, exact.replace("当前售价 ¥ 7.99", "当前售价 ¥ 11"), now), /标价和实付不一致/);
});

test("reports a refreshed price only when the same offer and terms are verified", () => {
  assert.equal(readDiningQuote(item, changed, now).menuPriceFen, 899);
  const fixed = { ...item, quoteSource: { ...item.quoteSource, fixedPriceFen: 799 } };
  assert.throws(() => readDiningQuote(fixed, changed, now), /商家商品图的活动价不一致/);
});

test("does not replace a record with older, future or invalid dates", () => {
  for (const date of ["11月20日 12:10", "12月1日 23:59", "11月31日 12:10"]) {
    assert.throws(() => readDiningQuote(item, exact.replace("12月1日 12:10", date), now), /报价日期无效/);
  }
  assert.throws(() => readDiningQuote(item, exact.replace("12月1日 12:10", "11月28日 12:10"), now), /比现有记录更旧/);
  assert.throws(() => readDiningQuote({ ...item, deal: { ...item.deal, validUntil: "2026-11-30" } }, exact, now), /超出登记的核销期间/);
  assert.throws(() => readDiningQuote({ ...item, deal: { ...item.deal, validFrom: "2026-12-02" } }, exact, now), /超出登记的核销期间/);
});

test("keeps a valid previous-year quotation during New Year rollover", () => {
  const recent = { ...item, verifiedOn: "2026-12-30", deal: { platform: "MEITUAN" } };
  const quote = readDiningQuote(recent, exact.replace("12月1日 12:10", "12月31日 20:01"), new Date("2027-01-01T04:10:00Z"));
  assert.equal(quote.verifiedOn, "2026-12-31");
});

test("validates offline catalog identity, exact price and checkout restrictions", () => {
  assert.doesNotThrow(() => validateCatalog(catalog(bundled)));
  assert.throws(() => validateCatalog(catalog(bundled, bundled)), /重复/);
  assert.throws(() => validateCatalog(catalog({ ...bundled, minPrice: 8 })), /预算界限/);
  assert.throws(() => validateCatalog(catalog({ ...bundled, verifiedOn: "2026-11-31" })), /日期无效/);
  assert.throws(() => validateCatalog(catalog({ ...bundled, deal: { ...bundled.deal, periods: ["ALL"] } })), /时段限制/);
  assert.throws(() => validateCatalog(catalog({ ...bundled, deal: { ...bundled.deal, redeemBefore: "10:60" } })), /时段限制/);
});

async function temporaryCatalog(t, records) {
  const directory = await mkdtemp(fileURLToPath(new URL(".dining-deal-refresh-", import.meta.url)));
  const file = join(directory, "dining-deals.json");
  t.after(async () => {
    await rm(file, { force: true });
    await rmdir(directory);
  });
  await writeFile(file, JSON.stringify(records), "utf8");
  return file;
}

test("apply skips offers past their expiry and refreshes an offer on its last day", async t => {
  const expired = {
    ...bundled, id: "dining_meituan_expired", sourceUrl: "https://www.shanyaohaicuo.cn/i/expired",
    deal: { ...bundled.deal, validUntil: "2026-11-30" },
  };
  const lastDay = { ...bundled, deal: { ...bundled.deal, validUntil: "2026-12-01" } };
  const file = await temporaryCatalog(t, catalog(expired, lastDay));
  const requested = [];
  await runRefresh(["--apply"], {
    file, now: new Date("2026-12-01T15:59:59Z"),
    request: async url => {
      requested.push(url.pathname);
      return new Response(changed);
    },
  });
  assert.deepEqual(requested, ["/i/example"]);
  const updated = JSON.parse(await readFile(file, "utf8"));
  assert.equal(updated.version, 2);
  assert.deepEqual(updated.items[0], expired);
  assert.deepEqual(updated.items[1], {
    ...lastDay, menuPriceFen: 899, minPrice: 8, maxPrice: 9, verifiedOn: "2026-12-01",
  });
});

test("apply preserves the complete catalog if a current source cannot be verified", async t => {
  const unknown = {
    ...bundled, id: "dining_meituan_unknown", sourceUrl: "https://www.shanyaohaicuo.cn/i/unknown",
  };
  const file = await temporaryCatalog(t, catalog(bundled, unknown));
  const original = await readFile(file, "utf8");
  await assert.rejects(() => runRefresh(["--apply"], {
    file, now,
    request: async url => new Response(url.pathname === "/i/example" ? changed : "<h1>页面变体</h1>"),
  }), /需要人工核对，文件未更新/);
  assert.equal(await readFile(file, "utf8"), original);
});
