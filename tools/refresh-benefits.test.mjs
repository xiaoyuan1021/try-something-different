import test from "node:test";
import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import { collectOffers, sourceAllowed, validateCatalog, verifyOffer } from "./refresh-benefits.mjs";

const items = JSON.parse(await readFile(new URL("../app/src/main/assets/deals.json", import.meta.url), "utf8"));
const kid = items.find(item => item.id === "kfc-crazy-thursday");
const bank = items.find(item => item.category === "BANK_DISCOUNT");
const ai = items.find(item => item.id === "aliyun-model-studio-new-trial");
const official = item => `<article>请先确认活动渠道、门店、商品供应和账号资格，具体优惠与领取规则均以当期活动官方页面为准。${item.sourceChecks.map(marker => ` <p>${marker}</p>`).join("")}</article>`;

test("bundled rows have only the three allowed categories and exact official sources", () => {
  assert.doesNotThrow(() => validateCatalog(items));
  assert.doesNotThrow(() => validateCatalog([]));
  assert.deepEqual(new Set(items.map(item => item.category)), new Set(["BRAND_OFFICIAL", "AI_OFFICIAL", "BANK_DISCOUNT"]));
  for (const invalid of [
    { ...kid, category: undefined },
    { ...kid, evidence: "REFERENCE" },
    { ...kid, sourceUrl: "https://apps.apple.com@outside.example/cn/app/app/id587238847" },
    { ...bank, sourceUrl: "https://www.psbc.com/cn/grfw/xyk/tyhd/qgthhd/202609/p.html" },
    { ...bank, kind: "COUPON" },
    { ...bank, debitCardEligible: false },
    { ...bank, schedule: { ...bank.schedule, start: "2026-02-30" } },
    { ...ai, trialDays: undefined },
  ]) assert.throws(() => validateCatalog([invalid]));
  assert.equal(sourceAllowed("AI_OFFICIAL", kid.sourceUrl), false);
  assert.equal(sourceAllowed("BRAND_OFFICIAL", `${kid.sourceUrl}?outside=1`), false);
});

test("official evidence, withdrawal and challenge pages are distinguished", () => {
  const html = official(kid).replace("周四上APP", "周四上<b>App</b>");
  assert.equal(verifyOffer(kid, html), true);
  assert.equal(verifyOffer(kid, html.replace("周四上", "星期三上")), false);
  assert.equal(verifyOffer(kid, html + "本活动已提前结束"), false);
  assert.equal(verifyOffer(kid, `<script>${html}</script>`), null);
  assert.equal(verifyOffer(kid, "<title>请完成安全验证</title>" + html), null);
});

test("ordinary network failure does not confirm other sources or extend the last real date", async () => {
  const datesBefore = items.map(item => item.checkedOn);
  const visited = [];
  const result = await collectOffers([kid, bank, ai], "2026-12-01", async (url, options) => {
    assert.equal(options.redirect, "error");
    visited.push(url);
    if (url === bank.sourceUrl) throw new Error("offline");
    return new Response(url === kid.sourceUrl ? official(kid) : official(ai) + "本活动已终止");
  });
  assert.equal(visited.length, 3);
  assert.deepEqual(result.map(row => [row.id, row.confirmed]), [[kid.id, true], [bank.id, null], [ai.id, false]]);
  assert.deepEqual(items.map(item => item.checkedOn), datesBefore);
  assert.deepEqual(await collectOffers([bank], "2027-01-01", () => assert.fail("expired offer must not fetch")), []);
});
