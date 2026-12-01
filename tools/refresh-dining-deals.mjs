import { readFile, rename, rm, writeFile } from "node:fs/promises";
import { fileURLToPath, pathToFileURL } from "node:url";

const catalogFile = fileURLToPath(new URL("../app/src/main/assets/dining-deals.json", import.meta.url));
const trackerOrigin = "https://www.shanyaohaicuo.cn";
const chinaClock = new Intl.DateTimeFormat("en-CA", {
  timeZone: "Asia/Shanghai", year: "numeric", month: "2-digit", day: "2-digit",
});
const dayMs = 86_400_000;
const htmlEntities = { "&amp;": "&", "&quot;": '"', "&apos;": "'", "&nbsp;": " " };

function visibleText(html) {
  return html
    .replace(/<(script|style)\b[^>]*>[\s\S]*?<\/\1>/gi, " ")
    .replace(/<[^>]*>/g, " ")
    .replace(/&(?:amp|quot|apos|nbsp);/g, entity => htmlEntities[entity])
    .replace(/\s+/g, " ")
    .trim();
}

function priceFen(text) {
  const [yuan, fraction = ""] = text.replace(/\s+/g, "").split(".");
  const fen = Number(yuan) * 100 + Number(fraction.padEnd(2, "0"));
  if (!Number.isSafeInteger(fen) || fen <= 0) throw new Error("没有可比较的实付金额");
  return fen;
}

function quoteDate(month, day, hour, minute, now) {
  const parts = Object.fromEntries(chinaClock.formatToParts(now).map(part => [part.type, part.value]));
  let year = Number(parts.year);
  const today = Date.UTC(year, Number(parts.month) - 1, Number(parts.day));
  if (Date.UTC(year, month - 1, day) > today) year--;
  const date = new Date(Date.UTC(year, month - 1, day));
  const quotedAt = date.getTime() + (hour - 8) * 3_600_000 + minute * 60_000;
  if (date.getUTCMonth() !== month - 1 || date.getUTCDate() !== day || hour > 23 || minute > 59 ||
      quotedAt > now.getTime() || today - date.getTime() > 7 * dayMs) {
    throw new Error("报价日期无效、尚未发生或超过七天");
  }
  return date.toISOString().slice(0, 10);
}

function sourceUrl(item) {
  const url = new URL(item.sourceUrl);
  if (url.origin !== trackerOrigin || !/^\/i\/[a-z0-9]+$/.test(url.pathname) ||
      url.username || url.password || url.search || url.hash) {
    throw new Error("不是已支持的公开商品报价页");
  }
  return url;
}

function dateInChina(now) {
  const parts = Object.fromEntries(chinaClock.formatToParts(now).map(part => [part.type, part.value]));
  return `${parts.year}-${parts.month}-${parts.day}`;
}

export function readDiningQuote(item, html, now = new Date()) {
  sourceUrl(item);
  if (item.deal.platform !== "MEITUAN" || !item.quoteSource?.title || !item.quoteSource?.imageUrl) {
    throw new Error("缺少受支持的报价来源或品项标识");
  }
  const heading = visibleText(html.match(/<h1\b[^>]*>([\s\S]*?)<\/h1>/i)?.[1] ?? "");
  const text = visibleText(html);
  const image = html.match(/(?:href|src)="(https:\/\/img\.meituan\.net\/content\/[^"\s]+)"/)?.[1];
  if (heading !== item.quoteSource.title || image !== item.quoteSource.imageUrl ||
      !text.includes(`${item.brand} 团购 到店核销`)) {
    throw new Error("商品、品牌、图片或核销方式有变，需要人工核对");
  }
  if (!text.includes("数据来自美团。") || !text.includes("去美团领券") ||
      /已下架|已失效|已售罄|活动已结束|暂无可售/.test(text)) {
    throw new Error("没有可核对的美团团购价或已失效");
  }
  const amount = String.raw`(\d+(?:\s*\.\s*\d{1,2})?)`;
  const quote = new RegExp(
    String.raw`成交价 当前售价 ¥\s*${amount}\s+到手价 叠加可用优惠后 ¥\s*${amount}\s+优惠 暂无其他优惠，到手价即成交价。 判定依据 (\d{1,2})月(\d{1,2})日 (\d{1,2}):(\d{2}) 的报价`,
    "g",
  );
  const matches = [...text.matchAll(quote)];
  if (matches.length !== 1) throw new Error("未找到唯一的无额外门槛实付报价");
  const [, current, paid, month, day, hour, minute] = matches[0];
  const menuPriceFen = priceFen(paid);
  if (menuPriceFen !== priceFen(current)) throw new Error("标价和实付不一致，需要人工核对");
  if (item.quoteSource.fixedPriceFen !== undefined && menuPriceFen !== item.quoteSource.fixedPriceFen) {
    throw new Error("跟踪价和商家商品图的活动价不一致，需要人工核对");
  }
  const verifiedOn = quoteDate(Number(month), Number(day), Number(hour), Number(minute), now);
  const today = dateInChina(now);
  if (verifiedOn < item.verifiedOn || (item.deal.validFrom && today < item.deal.validFrom) ||
      (item.deal.validUntil && today > item.deal.validUntil)) {
    throw new Error("来源报价比现有记录更旧，或已超出登记的核销期间");
  }
  return { menuPriceFen, minPrice: Math.floor(menuPriceFen / 100), maxPrice: Math.ceil(menuPriceFen / 100), verifiedOn };
}

async function readSource(item, now, request) {
  const response = await request(sourceUrl(item), { redirect: "error", signal: AbortSignal.timeout(20_000) });
  if (!response.ok) throw new Error(`来源返回 HTTP ${response.status}`);
  return readDiningQuote(item, await response.text(), now);
}

function isCalendarDate(value) {
  return typeof value === "string" && /^\d{4}-\d{2}-\d{2}$/.test(value) &&
    Number.isFinite(Date.parse(value)) && new Date(value).toISOString().slice(0, 10) === value;
}

export function validateCatalog(catalog) {
  if (!Number.isSafeInteger(catalog?.version) || catalog.version < 1 ||
      !Array.isArray(catalog.items) || !catalog.items.length) {
    throw new Error("团购数据源缺少版本或商品记录");
  }
  const ids = new Set();
  const urls = new Set();
  for (const item of catalog.items) {
    const { id, deal, quoteSource, menuPriceFen, minPrice, maxPrice } = item;
    const href = sourceUrl(item).href;
    if (!/^[a-z0-9_]+$/.test(id ?? "") || ids.has(id) || urls.has(href)) {
      throw new Error(`${id} 重复或无效的商品标识与来源`);
    }
    ids.add(id);
    urls.add(href);
    if (!Number.isSafeInteger(menuPriceFen) || menuPriceFen <= 0 ||
        minPrice !== Math.floor(menuPriceFen / 100) || maxPrice !== Math.ceil(menuPriceFen / 100) ||
        (quoteSource?.fixedPriceFen !== undefined && quoteSource.fixedPriceFen !== menuPriceFen)) {
      throw new Error(`${id} 价格或预算界限不一致`);
    }
    if (!isCalendarDate(item.verifiedOn) ||
        (deal?.validFrom !== undefined && !isCalendarDate(deal.validFrom)) ||
        (deal?.validUntil !== undefined && !isCalendarDate(deal.validUntil)) ||
        deal?.validFrom > deal?.validUntil) {
      throw new Error(`${id} 报价日期或核销日期无效`);
    }
    const requiredText = [item.title, item.brand, item.category, deal?.scope, deal?.contents, deal?.restrictions, quoteSource?.title];
    if (deal?.platform !== "MEITUAN" || requiredText.some(value => typeof value !== "string" || !value.trim()) ||
        !/^https:\/\/img\.meituan\.net\/content\/[a-z0-9]+\.(?:png|jpe?g|webp)$/i.test(quoteSource?.imageUrl ?? "")) {
      throw new Error(`${id} 缺少必要的券面信息或可核对的商品标识`);
    }
    if ((deal.requiresMembership !== undefined && typeof deal.requiresMembership !== "boolean") ||
        (deal.redeemBefore !== undefined && (typeof deal.redeemBefore !== "string" ||
          !/^(?:[01]\d|2[0-3]):[0-5]\d$/.test(deal.redeemBefore))) ||
        (deal.periods !== undefined && (!Array.isArray(deal.periods) ||
          deal.periods.some(period => !["MORNING", "LUNCH", "AFTERNOON", "EVENING"].includes(period))))) {
      throw new Error(`${id} 会员或时段限制无效`);
    }
  }
}

export async function runRefresh(args, { file = catalogFile, now = new Date(), request = fetch } = {}) {
  const [mode = "--check", ...rest] = args;
  if (rest.length || !["--validate", "--check", "--dry-run", "--apply"].includes(mode)) {
    throw new Error("用法  node tools/refresh-dining-deals.mjs [--validate | --check | --dry-run | --apply]");
  }
  const original = await readFile(file, "utf8");
  const catalog = JSON.parse(original);
  validateCatalog(catalog);
  if (mode === "--validate") {
    console.log(`离线校验通过，共 ${catalog.items.length} 条团购，目录版本 ${catalog.version}`);
    return;
  }
  const today = dateInChina(now);
  const checked = [];
  for (let first = 0; first < catalog.items.length; first += 3) {
    checked.push(...await Promise.allSettled(catalog.items.slice(first, first + 3).map(item => {
      return item.deal.validUntil && today > item.deal.validUntil ? null : readSource(item, now, request);
    })));
  }
  const changes = [];
  const issues = [];
  let skipped = 0;
  const items = catalog.items.map((item, index) => {
    const result = checked[index];
    if (result.status === "rejected") {
      issues.push(`${item.id} ${item.sourceUrl} ${result.reason.message}`);
      return item;
    }
    const quote = result.value;
    if (quote === null) {
      skipped++;
      console.log(`${item.id} 核销期已结束（${item.deal.validUntil}），保留历史报价`);
      return item;
    }
    if (Object.keys(quote).some(key => quote[key] !== item[key])) {
      changes.push(`${item.id}  ¥${(item.menuPriceFen / 100).toFixed(2)} → ¥${(quote.menuPriceFen / 100).toFixed(2)}  ${item.verifiedOn} → ${quote.verifiedOn}`);
    }
    return { ...item, ...quote };
  });
  for (const change of changes) console.log(change);
  for (const issue of issues) console.error(issue);
  if (issues.length) throw new Error(`${issues.length} 条来源需要人工核对，文件未更新`);
  if (mode === "--check" && changes.length) throw new Error(`${changes.length} 条记录有新报价，可用 --dry-run 检查或 --apply 接受`);
  if (mode !== "--apply" || !changes.length) {
    console.log(`核对 ${items.length - skipped} 条公开报价，发现 ${changes.length} 条变动，跳过 ${skipped} 条已过期活动`);
    return;
  }
  const temporary = `${file}.${process.pid}.tmp`;
  try {
    await writeFile(temporary, `${JSON.stringify({ ...catalog, version: catalog.version + 1, items }, null, 2)}\n`, { flag: "wx" });
    if (await readFile(file, "utf8") !== original) throw new Error("团购目录已被其他操作修改，请重新核对");
    await rename(temporary, file);
  } finally {
    await rm(temporary, { force: true });
  }
  console.log(`更新 ${changes.length} 条团购报价，版本升至 ${catalog.version + 1}`);
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  try {
    await runRefresh(process.argv.slice(2));
  } catch (error) {
    console.error(error.message);
    process.exitCode = 1;
  }
}
