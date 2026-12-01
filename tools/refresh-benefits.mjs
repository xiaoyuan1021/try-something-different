import { readFile, rename, writeFile } from "node:fs/promises";
import { pathToFileURL } from "node:url";

const catalog = new URL("../app/src/main/assets/deals.json", import.meta.url);
const cityDate = new Intl.DateTimeFormat("en-CA", { timeZone: "Asia/Shanghai", dateStyle: "short" });
const canceled = ["本活动已提前结束", "本活动已终止", "本活动已取消", "本活动已停止"];
const challenge = ["访问过于频繁", "请完成安全验证", "Access Denied", "Just a moment"];
const maxBytes = 2_000_000;

export function sourceAllowed(category, value) {
  let url;
  try { url = new URL(value); } catch { return false; }
  if (typeof value !== "string" || !value.startsWith("https://") || url.username || url.password || url.port ||
      url.search || url.hash || url.href !== value) return false;
  const { hostname, pathname } = url;
  if (category === "BRAND_OFFICIAL") {
    return (hostname === "apps.apple.com" && pathname.startsWith("/cn/app/") && pathname.endsWith("/id587238847")) ||
      (hostname === "m8.dominos.com.cn" && pathname === "/extraPage/appdown.html") ||
      (["www.starbucks.com.cn", "www-static.chinacdn.starbucks.com.cn"].includes(hostname) && pathname === "/help/msr/") ||
      (hostname === "www.mcdonalds.com.cn" && pathname === "/index/Services/membership-28/member-benefit");
  }
  if (category === "AI_OFFICIAL") {
    return (hostname === "cloud.tencent.com" && pathname.startsWith("/document/product/1823/")) ||
      (hostname === "cloud.baidu.com" && pathname === "/product/codingplan.html") ||
      (hostname === "help.aliyun.com" && pathname === "/zh/model-studio/new-free-quota");
  }
  return category === "BANK_DISCOUNT" && hostname === "www.psbc.com" && pathname.startsWith("/cn/grfw/yxk/jjkyhhd/");
}

const isText = value => typeof value === "string" && value.trim().length > 0;
const textList = value => Array.isArray(value) && value.length > 0 && value.every(isText);
const isoDay = value => /^20\d\d-\d\d-\d\d$/.test(value ?? "") &&
  Number.isFinite(Date.parse(value)) && new Date(value).toISOString().startsWith(value);
const isTime = value => /^(?:[01]\d|2[0-3]):[0-5]\d(?::[0-5]\d)?$/.test(value);

function validSchedule(schedule) {
  if (!schedule || !["WEEKLY", "UNSCHEDULED", "DATE_RANGE"].includes(schedule.rhythm) ||
      (schedule.weekDays && (!Array.isArray(schedule.weekDays) || !schedule.weekDays.every(day => Number.isInteger(day) && day >= 1 && day <= 7)))) return false;
  if (schedule.dailyStartsAt && !isTime(schedule.dailyStartsAt)) return false;
  if (schedule.lastDayEndsAt && !isTime(schedule.lastDayEndsAt)) return false;
  if (schedule.rhythm === "WEEKLY" && !schedule.weekDays?.length) return false;
  return schedule.rhythm !== "DATE_RANGE" || (isoDay(schedule.end) &&
    (schedule.start == null || (isoDay(schedule.start) && schedule.start <= schedule.end)));
}

function validKind(item) {
  switch (item.category) {
    case "BRAND_OFFICIAL": return ["FREE_DRINK", "BUY_ONE_GET_ONE", "COUPON", "DISCOUNT", "DRAW"].includes(item.kind);
    case "AI_OFFICIAL": return item.kind === "DISCOUNT" || (item.kind === "TRIAL" &&
      (isoDay(item.schedule.end) || (Number.isInteger(item.trialDays) && item.trialDays >= 1 && item.trialDays <= 365)));
    case "BANK_DISCOUNT": return item.kind === "PAYMENT_DISCOUNT" && item.debitCardEligible === true && isoDay(item.schedule.end);
    default: return false;
  }
}

export function validateCatalog(items) {
  if (!Array.isArray(items) || new Set(items.map(item => item?.id)).size !== items.length) throw new Error("优惠目录缺失或 ID 重复");
  for (const item of items) {
    if (!item || ![item.id, item.title, item.brand, item.benefit, item.eligibility, item.claimChannel, item.sourceLabel].every(isText) ||
        item.id.startsWith("personal:") || item.evidence !== "OFFICIAL" || !isoDay(item.checkedOn) ||
        !validSchedule(item.schedule) || !validKind(item) || !sourceAllowed(item.category, item.sourceUrl) ||
        !textList(item.steps) || !textList(item.sourceChecks)) {
      throw new Error(`活动 ${item?.id ?? "无 ID"} 缺少合规活动类别、门槛、日期或官方来源`);
    }
  }
}

const compact = text => text.replace(/[\s\u200b\uFEff]+/gu, "").toLowerCase();
const entities = { nbsp: " ", amp: "&", lt: "<", gt: ">", quot: '"', apos: "'" };
function normalize(html) {
  return compact(html.replace(/<(script|style)\b[^>]*>[\s\S]*?<\/\1\s*>/gi, " ").replace(/<[^>]+>/g, " ")
    .replace(/&(#x[0-9a-f]+|#\d+|nbsp|amp|lt|gt|quot|apos);/gi, (_, token) => {
      if (!token.startsWith("#")) return entities[token.toLowerCase()] ?? "";
      const code = token.startsWith("#x") ? Number.parseInt(token.slice(2), 16) : Number(token.slice(1));
      return code >= 0 && code <= 0x10ffff ? String.fromCodePoint(code) : "";
    }));
}

export function verifyOffer(item, html) {
  const text = normalize(html);
  if (text.length < 40 || challenge.some(marker => text.includes(compact(marker)))) return null;
  return item.sourceChecks.every(marker => text.includes(compact(marker))) && canceled.every(marker => !text.includes(marker));
}

async function fetchDocument(url, request) {
  const response = await request(url, { redirect: "error", signal: AbortSignal.timeout(10_000),
    headers: { "user-agent": "TrySomethingDifferent/benefits" } });
  if (!response.ok || !response.body) throw new Error(`HTTP ${response.status}`);
  const reader = response.body.getReader();
  const decoder = new TextDecoder();
  let bytes = 0;
  let html = "";
  for (;;) {
    const { value, done } = await reader.read();
    if (done) return html + decoder.decode();
    bytes += value.byteLength;
    if (bytes > maxBytes) {
      await reader.cancel();
      throw new Error("官方资料超出大小范围");
    }
    html += decoder.decode(value, { stream: true });
  }
}

export async function collectOffers(items, today, request = fetch) {
  validateCatalog(items);
  const sources = new Map();
  for (const item of items) {
    if (item.schedule.end && item.schedule.end < today) continue;
    const matches = sources.get(item.sourceUrl) ?? [];
    matches.push(item);
    sources.set(item.sourceUrl, matches);
  }
  const rows = await Promise.all([...sources].map(async ([url, items]) => {
    try {
      const html = await fetchDocument(url, request);
      return items.map(item => ({ id: item.id, url, confirmed: verifyOffer(item, html) }));
    } catch {
      return items.map(item => ({ id: item.id, url, confirmed: null }));
    }
  }));
  return rows.flat();
}

if (process.argv[1] && pathToFileURL(process.argv[1]).href === import.meta.url) {
  try {
    const [mode = "--dry-run", ...rest] = process.argv.slice(2);
    if (rest.length || !["--check", "--dry-run", "--discover", "--write"].includes(mode)) {
      throw new Error("用法  node tools/refresh-benefits.mjs [--check | --dry-run | --discover | --write]");
    }
    const items = JSON.parse(await readFile(catalog, "utf8"));
    validateCatalog(items);
    if (mode === "--check") {
      console.log(`${items.length} 条官方活动通过目录校验`);
    } else {
      const today = cityDate.format(new Date());
      const checks = await collectOffers(items, today);
      const ok = new Set(checks.filter(row => row.confirmed === true).map(row => row.id));
      if (mode === "--discover") console.log(JSON.stringify(checks, null, 2));
      if (mode === "--write" && ok.size) {
        const checked = items.map(item => ok.has(item.id) ? { ...item, checkedOn: today } : item);
        if (JSON.stringify(items) !== JSON.stringify(checked)) {
          const temp = new URL(`deals.${process.pid}.tmp`, catalog);
          await writeFile(temp, `${JSON.stringify(checked, null, 2)}\n`, { encoding: "utf8", flag: "wx" });
          await rename(temp, catalog);
        }
      }
      console.error(`已确认 ${ok.size}/${checks.length} 条；规则待核实 ${checks.filter(row => row.confirmed === false).length} 条；网页不可读 ${checks.filter(row => row.confirmed == null).length} 条。`);
      if (checks.length && !ok.size) process.exitCode = 1;
    }
  } catch (error) {
    console.error(error.message);
    process.exitCode = 1;
  }
}
