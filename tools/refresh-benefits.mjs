import { readFile } from "node:fs/promises";
import { pathToFileURL } from "node:url";
import { isDeepStrictEqual } from "node:util";

const catalog = new URL("../app/src/main/assets/deals.json", import.meta.url);
const community = "https://sheng.ganfan.work";
export const spdb = "https://www.spdbccc.com.cn/zh/wap/channel/app/2026/cy/tk1.html";
export const feeds = ["lifestyle", "bank_payment"].map(type => `${community}/feed/category/${type}.xml`);
const offerId = /^offer-[a-f0-9]{20}$/;
const drinks = /奶茶|茶饮|饮品|咖啡|果茶|星巴克|喜茶|古茗|蜜雪|茶百道|瑞幸|霸王茶姬|沪上阿姨|奈雪|爷爷不泡茶|甜啦啦|库迪|一点点|CoCo|益禾堂|茶颜悦色|乐乐茶/i;
const discounts = /免单|0元|免费|买[一1]送[一1]|第二[杯件].{0,8}(半价|1元)|代金券|兑换券|饮品券|咖啡券|[0-9]+元购|满.{1,7}减|立减/;
const other = /香港|澳门|台湾|海外|日本|韩国|美国|酒店|机票|租车|门票|编程|开发者|软件会员|返现/;
const aliases = new Map([
  ["offer-f2bed2879220cc7f20bc", "luckin-doubao-onboarding"],
  ["offer-d9e7ce5b347005930d6a", "guming-dec-drink-draw"],
]);
const cityDate = new Intl.DateTimeFormat("sv-SE", { timeZone: "Asia/Shanghai" });
const entity = { amp: "&", quot: '"', apos: "'", nbsp: " ", lt: "<", gt: ">" };
const drinkBrands = new Set(["瑞幸咖啡", "蜜雪冰城", "茶百道", "喜茶", "霸王茶姬", "古茗", "奈雪的茶", "星巴克", "皮爷咖啡"]);

const plain = value => value.replace(/<!\[CDATA\[|\]\]>/g, "").replace(/<[^>]*>/g, " ")
  .replace(/&(amp|quot|apos|nbsp|lt|gt);/g, (_, key) => entity[key])
  .replace(/&#(x[0-9a-f]+|[0-9]+);/gi, (_, value) => {
    const point = value[0].toLowerCase() === "x" ? Number.parseInt(value.slice(1), 16) : Number(value);
    return point <= 0x10ffff ? String.fromCodePoint(point) : " ";
  }).replace(/[\s\u200b]+/g, " ").trim();
const inside = (value, tag) => plain(new RegExp(`<${tag}\\b[^>]*>(.*?)</${tag}>`, "is").exec(value)?.[1] ?? "");
const date = value => /^\d{4}-\d{2}-\d{2}$/.test(value ?? "") && Number.isFinite(Date.parse(value)) &&
  new Date(value).toISOString().slice(0, 10) === value;
const distance = (first, second) => (Date.parse(second) - Date.parse(first)) / 86400000;
const toIso = (year, month, day) => `${year}-${month.padStart(2, "0")}-${day.padStart(2, "0")}`;

export function parseFeed(xml, today) {
  if (!xml.includes("<rss") || !xml.includes("</rss>") || !xml.includes("<channel>")) throw new Error("订阅格式已变更");
  const candidates = new Map();
  for (const [, item] of xml.matchAll(/<item>(.*?)<\/item>/gis)) {
    const id = inside(item, "guid").replace(/^coupon:/, "");
    const link = inside(item, "link");
    const title = inside(item, "title");
    const summary = inside(item, "description");
    const stamp = new Date(inside(item, "pubDate"));
    if (!offerId.test(id) || ![`${community}/offers/${id}`, `https://sheng.playai.ren/offers/${id}`].includes(link) ||
        !drinks.test(title) || !discounts.test(`${title} ${summary}`) || other.test(title) || !Number.isFinite(stamp.getTime())) continue;
    const reportedOn = cityDate.format(stamp);
    const elapsed = distance(reportedOn, today);
    if (elapsed < 0 || elapsed > 30) continue;
    candidates.set(id, { id, title, reportedOn, sourceUrl: `${community}/offers/${id}` });
    if (candidates.size >= 8) break;
  }
  return [...candidates.values()];
}

export function readCommunityOffer(candidate, html, today) {
  if (inside(html, "h1") !== candidate.title) return null;
  const brand = plain(/<span class="cp-issuer">(.*?)<\/span>/is.exec(html)?.[1] ?? "");
  if (!brand || brand.length > 28) return null;
  const facts = new Map([...html.matchAll(/<dt>([^<]+)<\/dt>\s*<dd>(.*?)<\/dd>/gis)]
    .map(([, name, value]) => [plain(name), plain(value)]));
  const range = /(\d{4}-\d{2}-\d{2})\s*(?:至|到|[—–~～])\s*(\d{4}-\d{2}-\d{2})/.exec(facts.get("领取时间") ?? facts.get("活动期间") ?? "");
  if (!range) return null;
  const [, start, end] = range;
  if (!date(start) || !date(end) || end < start || distance(end, today) > 7 || distance(today, start) > 30) return null;
  const part = [...html.matchAll(/<div class="cp-reward">(.*?)<\/div>/gis)].map(m => m[1])
    .find(text => drinks.test(inside(text, "h3")) && discounts.test(inside(text, "h3")));
  if (!part) return null;
  const benefit = inside(part, "h3").slice(0, 160);
  const channel = plain(/<p><b>领取／报名渠道：<\/b>(.*?)<\/p>/is.exec(part)?.[1] ?? "");
  if (!channel) return null;
  const list = /<ul class="cp-steps">(.*?)<\/ul>/is.exec(html)?.[1] ?? "";
  const steps = [...list.matchAll(/<p[^>]*>(.*?)<\/p>/gis)].map(m => plain(m[1]))
    .filter(step => step.length >= 6 && step.length <= 180 && !step.includes("mp://")).slice(0, 3);
  const qualifier = plain(/<p>(?!<b>)(.*?)<\/p>/is.exec(part)?.[1] ?? "");
  const eligibility = [qualifier, facts.get("活动整体安排")].filter(Boolean).join("；").slice(0, 200);
  const kind = /抽奖|有机会|随机/.test(`${candidate.title} ${benefit}`) ? "COUPON"
    : /免单|0元|免费/.test(benefit) ? "FREE_DRINK" : /买[一1]送[一1]/.test(benefit) ? "BUY_ONE_GET_ONE" : "COUPON";
  const status = /<span\b[^>]*data-status="(?:ended|expired)"[^>]*>/i.test(html) ? "EXPIRED"
    : /<span\b[^>]*data-status="sold[_-]out"[^>]*>\s*(?:已领完|已抢完|已售罄)/i.test(html) ? "SOLD_OUT" : "LEAD";
  return { id: `rss-${candidate.id}`, title: candidate.title.slice(0, 80), brand, benefit, kind, status, evidence: "REFERENCE",
    schedule: { rhythm: "DATE_RANGE", start, end }, sourceUrl: candidate.sourceUrl, checkedOn: candidate.reportedOn,
    sourceLabel: "省省吧公开订阅", claimChannel: channel, scope: facts.get("适用地区") ?? "",
    eligibility: eligibility || "按活动页要求的账号、商品和门店范围核对，名额与库存未独立确认。",
    steps: steps.length ? steps : [`从来源查看活动路径，在${channel}的官方活动页核对并参与。`],
    collector: "community", campaignKey: aliases.get(candidate.id) };
}

export function readSpdbTeaOffers(html, today) {
  const sections = html.split("一、活动时间").slice(1);
  const items = new Map();
  let parsedPeriod = false;
  for (const section of sections) {
    const rules = plain(section);
    const interval = /(\d{4})年(\d{1,2})月(\d{1,2})日[（(]\d{1,2}[:：]\d{2}[）)]\s*[-—–至]\s*(\d{4})年(\d{1,2})月(\d{1,2})日[（(](\d{1,2})[:：](\d{2})[）)]/.exec(rules);
    if (!interval) continue;
    const start = toIso(...interval.slice(1, 4));
    const end = toIso(...interval.slice(4, 7));
    const lastDayEndsAt = `${interval[7].padStart(2, "0")}:${interval[8]}`;
    if (!date(start) || !date(end)) continue;
    parsedPeriod = true;
    if (today > end || distance(today, start) > 14 || !rules.includes("浦发银行个人信用卡主卡") ||
        !rules.includes("浦大喜奔") || !rules.includes("每月累计限购买1次")) continue;
    for (const [, table] of section.matchAll(/<table\b[^>]*>(.*?)<\/table>/gis)) {
      let slot = "";
      for (const [, row] of table.matchAll(/<tr\b[^>]*>(.*?)<\/tr>/gis)) {
        const cells = [...row.matchAll(/<td\b[^>]*>(.*?)<\/td>/gis)].map(m => plain(m[1]));
        if (cells.length === 4) slot = cells[0];
        if (cells.length < 3 || cells.length > 4 || slot.includes("美运")) continue;
        const [brand, mechanism, quotaText] = cells.slice(-3);
        const quota = /^([0-9]+)\s*\/\s*活动日$/.exec(quotaText)?.[1];
        const dailyStartsAt = /10:00|10:30|11:00/.exec(slot)?.[0];
        if (!drinkBrands.has(brand) || !quota || !dailyStartsAt) continue;
        const saturday = /^周六1元购[:：]\s*活动期间每周六1元购(.+)$/.exec(mechanism);
        const daily = /^(?:半价天天有|天天1元购|天天9块9)[:：]\s*活动期间(?:每)?周一至周日(\d+(?:\.\d{1,2})?)元购(.+)$/.exec(mechanism);
        if (!saturday && !daily) continue;
        const [cost, product] = saturday ? ["1", saturday[1]] : daily.slice(1);
        const id = `spdb-${start.slice(0, 7)}-${brand}-${saturday ? "sat" : "daily"}`;
        const eligibility = saturday ? dailyStartsAt === "11:00"
          ? "浦发个人信用卡主卡，且超6会员 S3 或卓信 V+ V3 及以上；该场次每月限购 1 次。"
          : "浦发个人信用卡主卡。周六 10:00 与 10:30 场合计每月限购 1 次；指定浦发信用卡支付。"
          : "浦发个人信用卡主卡，指定卡支付；每日优惠合计每月最多购买 2 次，单品每月最多 1 份。";
        items.set(id, { id, title: `${cost}元购${product}`, brand, benefit: `付 ${cost} 元购 ${product}`, kind: "COUPON", status: "CLAIMABLE",
          details: `每场公开名额 ${quota} 份，先到先得。`, eligibility, sourceUrl: spdb, checkedOn: today, evidence: "OFFICIAL",
          sourceLabel: "浦发信用卡官方活动细则", scope: "中国内地指定可核销门店", claimChannel: "浦大喜奔 App → 66 生活",
          steps: ["打开浦大喜奔 App，在 66 生活搜索「茶咖」。", "到对应场次选择商品，用符合条件的浦发卡付款。", "查看券的核销期限及指定门店。"],
          schedule: { rhythm: "DATE_RANGE", start, end, weekDays: saturday ? [6] : [], dailyStartsAt, lastDayEndsAt },
          collector: "spdb-tea", campaignKey: id });
      }
    }
  }
  if (!parsedPeriod) throw new Error("浦发活动日期格式已变更");
  return [...items.values()];
}

export function mergeOffers(bundled, discovered) {
  const items = new Map();
  for (const item of [...bundled, ...discovered]) {
    const key = item.campaignKey ?? item.id;
    const previous = items.get(key);
    if (!previous) items.set(key, item);
    else if ((item.evidence === "OFFICIAL" && previous.evidence !== "OFFICIAL") ||
        (item.evidence === previous.evidence && previous.sourceUrl === item.sourceUrl)) {
      const next = { ...item, id: previous.id };
      if (!isDeepStrictEqual({ ...next, checkedOn: previous.checkedOn }, previous)) items.set(key, next);
    }
  }
  return [...items.values()];
}

async function document(url, request) {
  if (![spdb, ...feeds].includes(url) && !new RegExp(`^${community.replaceAll(".", "\\.")}/offers/offer-[a-f0-9]{20}$`).test(url)) {
    throw new Error("未配置的来源");
  }
  const response = await request(url, { redirect: "error", signal: AbortSignal.timeout(10_000),
    headers: { "user-agent": "TrySomethingDifferent-benefits" } });
  if (!response.ok) throw new Error(`HTTP ${response.status}`);
  const body = await response.text();
  if (Buffer.byteLength(body, "utf8") > 1_500_000) throw new Error("公开资料超出大小范围");
  return body;
}

export async function collectOffers(today, request = fetch) {
  const sources = await Promise.allSettled([
    document(spdb, request).then(html => readSpdbTeaOffers(html, today)),
    ...feeds.map(url => document(url, request).then(xml => parseFeed(xml, today))),
  ]);
  const [bank, ...reports] = sources;
  const candidates = new Map(reports.flatMap(result => result.status === "fulfilled" ? result.value : [])
    .map(candidate => [candidate.id, candidate]));
  const details = await Promise.allSettled([...candidates.values()].map(candidate =>
    document(candidate.sourceUrl, request).then(html => readCommunityOffer(candidate, html, today))));
  const offers = [...(bank.status === "fulfilled" ? bank.value : []), ...details.flatMap(result =>
    result.status === "fulfilled" && result.value ? [result.value] : [])];
  return { offers, status: sources.map((result, index) => ({ url: [spdb, ...feeds][index], ok: result.status === "fulfilled" })),
    detailFailures: details.filter(result => result.status === "rejected").length };
}

export function validateCatalog(items) {
  if (!Array.isArray(items) || !items.length || new Set(items.map(item => item.id)).size !== items.length) throw new Error("优惠目录缺失或 ID 重复");
  for (const item of items) {
    const { title, brand, benefit, evidence, kind, schedule, sourceUrl, eligibility, steps, claimChannel, channelUrl } = item;
    const text = [title, brand, benefit, eligibility].every(field => typeof field === "string" && field.trim());
    const dates = schedule?.rhythm !== "DATE_RANGE" || (date(schedule.start) && date(schedule.end) && schedule.end >= schedule.start &&
      (!schedule.weekDays || schedule.weekDays.every(day => Number.isInteger(day) && day >= 1 && day <= 7)));
    if (!text || !dates || !["OFFICIAL", "REFERENCE"].includes(evidence) || !["FREE_DRINK", "BUY_ONE_GET_ONE", "COUPON"].includes(kind) ||
        !/^https:\/\/[^/]+\//.test(sourceUrl ?? "") || !Array.isArray(steps) || !steps.length || !(claimChannel || channelUrl)) {
      throw new Error(`${item.id} 缺少可核对的优惠、领取条件、日期或来源`);
    }
  }
}

if (process.argv[1] && pathToFileURL(process.argv[1]).href === import.meta.url) {
  try {
    const [mode = "--dry-run", ...rest] = process.argv.slice(2);
    if (rest.length || !["--check", "--dry-run", "--discover"].includes(mode)) throw new Error("用法  node tools/refresh-benefits.mjs [--check | --dry-run | --discover]");
    const bundled = JSON.parse(await readFile(catalog, "utf8"));
    if (mode === "--check") {
      validateCatalog(bundled);
      console.log(`${bundled.length} 条生活优惠通过目录校验`);
    } else {
      const { offers, status, detailFailures } = await collectOffers(cityDate.format(new Date()));
      const count = status.filter(source => source.ok).length;
      if (!count) throw new Error("本次全部公开来源无法读取，应用将保留缓存与内置活动");
      const combined = mergeOffers(bundled, offers);
      if (mode === "--discover") console.log(JSON.stringify(offers, null, 2));
      console.error(`当前 ${count}/${status.length} 个公开来源可读取，采集 ${offers.length} 条，合并后 ${combined.length} 条，${detailFailures} 个详情读取失败`);
    }
  } catch (error) {
    console.error(error.message);
    process.exitCode = 1;
  }
}
