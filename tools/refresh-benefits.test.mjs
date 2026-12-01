import assert from "node:assert/strict";
import test from "node:test";
import { collectOffers, feeds, mergeOffers, parseFeed, readCommunityOffer, readSpdbTeaOffers, spdb } from "./refresh-benefits.mjs";

const today = "2026-12-01";
const id = "offer-d9e7ce5b347005930d6a";
const publication = label => `<rss><channel><item><guid>coupon:${id}</guid><title>${label}</title>
  <link>https://sheng.playai.ren/offers/${id}</link><pubDate>Tue, 01 Dec 2026 05:00:01 GMT</pubDate>
  <description>抽饮品免单券</description></item></channel></rss>`;
const offer = (status = "active") => `<h1>古茗饮品券抽奖</h1><span class="cp-issuer">古茗</span>
  <span data-status="${status}">${status === "sold_out" ? "已领完" : "进行中"}</span>
  <div class="cp-reward"><h3>抽奖有机会获得古茗饮品免单券。</h3><p><b>领取／报名渠道：</b>微信</p></div>
  <ul class="cp-steps"><li><p>打开古茗小程序查询活动。</p></li></ul>
  <dl><dt>活动期间</dt><dd>2026-12-01 至 2026-12-04</dd></dl>`;
const bankMonth = (month, quota) => `<strong>一、活动时间</strong>2026年${month}月1日（10：00）-2026年${month}月30日（17：00）
  <p>浦发银行个人信用卡主卡；浦大喜奔；每月累计限购买1次。</p>
  <table><tr><td>10:00场</td><td>瑞幸咖啡</td><td>周六1元购：活动期间每周六1元购瑞幸咖啡饮品兑换券</td><td>${quota}/活动日</td></tr>
  <tr><td>美运专场 10:00</td><td>瑞幸咖啡</td><td>周六1元购：活动期间每周六1元购瑞幸咖啡饮品兑换券</td><td>1060/活动日</td></tr></table>`;

test("filters incidental references to free benefits and rejects untrusted detail links", () => {
  const legitimate = publication("古茗饮品券抽奖");
  assert.equal(parseFeed(legitimate, today).length, 1);
  assert.equal(parseFeed(publication("软件开发者免费礼包"), today).length, 0);
  assert.equal(parseFeed(legitimate.replace("sheng.playai.ren", "ca.example"), today).length, 0);
  assert.equal(parseFeed(legitimate, "2027-02-01").length, 0);
});

test("requires explicit calendar dates and does not treat finite quantity as sold out", () => {
  const [candidate] = parseFeed(publication("古茗饮品券抽奖"), today);
  assert.equal(readCommunityOffer(candidate, offer(), today).status, "LEAD");
  assert.equal(readCommunityOffer(candidate, offer("sold_out"), today).status, "SOLD_OUT");
  assert.equal(readCommunityOffer(candidate, offer().replace("2026-12-04", "2026-02-30"), today), null);
  assert.equal(readCommunityOffer(candidate, offer().replace("活动期间", "来源日期"), today), null);
});

test("extracts the currently documented bank offer, not a previous month or Amex-only offer", () => {
  const [current] = readSpdbTeaOffers(bankMonth(11, 200) + bankMonth(12, 2600), today);
  assert.deepEqual(current.schedule.weekDays, [6]);
  assert.equal(current.schedule.dailyStartsAt, "10:00");
  assert.equal(current.schedule.lastDayEndsAt, "17:00");
  assert.match(current.details, /2600/);
  assert.equal(current.campaignKey, "spdb-2026-12-瑞幸咖啡-sat");
});

test("partial refresh preserves bundled official offer IDs and terms", async () => {
  const result = await collectOffers(today, async url => {
    if (url === feeds[0]) return new Response(publication("古茗饮品券抽奖"));
    if (url === `https://sheng.ganfan.work/offers/${id}`) return new Response(offer());
    return new Response(null, { status: 503 });
  });
  assert.deepEqual(result.status.map(source => source.ok), [false, true, false]);
  const [lead] = result.offers;
  const official = { ...lead, id: "favorite-id", sourceUrl: spdb, evidence: "OFFICIAL", status: "CLAIMABLE" };
  assert.deepEqual(mergeOffers([official], [lead]), [official]);
  assert.deepEqual(mergeOffers([lead], []), [lead]);
});
