import { readFile, rename, writeFile, unlink } from "node:fs/promises";
import { createHash } from "node:crypto";
import { setTimeout as pause } from "node:timers/promises";
import { fileURLToPath } from "node:url";
import { ikeaMenu, ikeaMenuLabel, sources, teaMenuLabel } from "./chain-menu-sources.mjs";

const asset = fileURLToPath(new URL("../app/src/main/assets/chain-menu.json", import.meta.url));
const categories = new Set(["MEAL", "MILK_TEA", "FRUIT_TEA", "PURE_TEA"]);
const checkedOn = new Intl.DateTimeFormat("sv-SE", { timeZone: "Asia/Shanghai" }).format(new Date());
const requestIntervalMs = 300;

function textOf(html) {
  return html.replace(/<(script|style)\b[^>]*>[\s\S]*?<\/\1>/gi, " ")
    .replace(/<[^>]*>/g, " ").replace(/&nbsp;|[\u200b\s]+/g, " ").trim();
}

function toFen(price) {
  const match = String(price).match(/^(\d+)(?:\.(\d{1,2}))?$/);
  if (!match) throw new Error(`缺少可核验的人民币单品价（${price}）`);
  const fen = Number(match[1]) * 100 + Number((match[2] ?? "").padEnd(2, "0"));
  if (!Number.isSafeInteger(fen) || fen <= 0 || fen > 100_000) {
    throw new Error(`价格超出菜单范围（${price}）`);
  }
  return fen;
}

function linkedData(html) {
  return [...html.matchAll(/<script\b[^>]*type=["']application\/ld\+json["'][^>]*>([\s\S]*?)<\/script>/gi)]
    .map((match) => JSON.parse(match[1]));
}

function readTea(html, sourceUrl, expectedBrand) {
  const product = linkedData(html).find((json) => json["@type"] === "Product" && json.url === sourceUrl);
  if (!product || !isText(product.brand?.name) || (expectedBrand && product.brand.name !== expectedBrand) ||
      product.offers?.priceCurrency !== "CNY" || !isText(product.name)) {
    throw new Error("商品、品牌或人民币报价结构与来源配置不匹配");
  }
  if (product.offers.availability !== "https://schema.org/InStock") {
    throw new Error("找不到在售状态");
  }
  const properties = product.additionalProperty ?? [];
  const scope = properties.filter((property) => property.name === "标签").map((property) => property.value).join(" ");
  if (/限定|专供/.test(product.name + scope)) throw new Error("商品为限定供应");
  return { title: product.name, priceFen: toFen(product.offers.price), brand: product.brand.name };
}

function ikeaCards(html) {
  const cards = new Map();
  for (const [card] of html.matchAll(/<article\b[^>]*\bbc[\w-]*__card\b[\s\S]*?<\/article>/gi)) {
    const title = textOf(card.match(/class="bcms-image-text-cards__title"[^>]*>([\s\S]*?)<\/div>/)?.[1] ?? "");
    if (!title) continue;
    const prices = [...card.matchAll(/class="bcms-image-text-cards__price"[^>]*>([\s\S]*?)<\/div>/g)]
      .map((match) => textOf(match[1]));
    const match = prices.length === 1 ? prices[0].match(/^¥(\d+(?:\.\d{1,2})?)(?:\s*\/\s*(.+))?$/) : null;
    if (cards.has(title) || !match) cards.set(title, null);
    else {
      const [, price, serving] = match;
      cards.set(title, { title: serving ? `${title}（${serving}）` : title, priceFen: toFen(price) });
    }
  }
  return cards;
}

function readReport(html, source) {
  const matches = [...textOf(html).matchAll(new RegExp(source.pricePattern, "g"))];
  if (matches.length !== 1) throw new Error("报道中没有找到唯一的价格证据");
  const priceFen = toFen(matches[0][1]);
  if (source.historicalPromotion) {
    return { title: source.title, priceFen: null, menuLabel: `${source.menuLabel} · 当时 ¥${(priceFen / 100).toFixed(2)}` };
  }
  return { title: source.title, priceFen };
}

function readListedDish(html, source) {
  if (!textOf(html).includes(source.title)) throw new Error("公开资料缺少对应菜品");
  return { title: source.title, priceFen: null };
}

function readPizzaHut(html, source) {
  const cards = [...html.matchAll(/<div class="product"\s+((?:[^"'>]|"[^"]*"|'[^']*')+)>([\s\S]*?)(?=<div class="product"\s|$)/g)]
    .filter(([, header]) => header.includes(`productid="${source.productId}"`) &&
      header.includes(`imenucn="${source.title}"`) && /\bcondid="0"/.test(header));
  if (cards.length !== 1) throw new Error("宅急送菜单缺少对应的唯一规格");
  const [, , card] = cards[0];
  const priceBlock = card.match(/<div class="price[^"\n]*">([\s\S]*?)<\/div>/)?.[1] ?? "";
  const prices = [...priceBlock.matchAll(/<span class="font16"><\/span>\s*<span class="font16 font-weight">([\d.]+)<\/span>元(?:\s*<span[^>]*>\/([^<]+)<\/span>)?/g)];
  const [, price, serving] = prices[0] ?? [];
  if (prices.length !== 1 || !priceBlock.includes('class="j-no-member-tag" value="1"') || serving !== source.serving) {
    throw new Error("宅急送菜单缺少对应规格的普通人民币标价");
  }
  return { title: serving ? `${source.title}（${serving}）` : source.title, priceFen: toFen(price) };
}

function readPhotoReceipt(data, source) {
  const digest = createHash("sha256").update(Buffer.from(data)).digest("hex");
  if (digest !== source.receiptSha256) throw new Error("订单照片已变更，需重新核对标价");
  return { title: source.title, priceFen: toFen(source.receiptPrice) };
}

function readMenuSnapshot(html, source) {
  const json = linkedData(html).flatMap((entry) => entry["@graph"] ?? [entry]);
  const menu = json.find((entry) => entry["@type"] === "Menu" && entry.url === source.sourceUrl);
  const brand = json.find((entry) => entry["@id"] === menu?.about?.["@id"]);
  if (brand?.name !== source.brand || !html.includes(source.photoUrl)) {
    throw new Error("菜单品牌或原始照片与已核对来源不匹配");
  }
  const offers = menu.hasMenuSection.flatMap((section) => section.hasMenuItem)
    .filter((item) => item?.["@type"] === "MenuItem" && item.name === source.menuTitle)
    .flatMap((item) => item.offers)
    .filter((offer) => offer?.["@type"] === "Offer" && offer.name === source.offerName && offer.priceCurrency === "CNY");
  if (offers.length !== 1) throw new Error("菜单找不到指定规格的唯一人民币标价");
  return { title: source.title, priceFen: toFen(offers[0].price) };
}

async function publicResponse(url, accept = "text/html") {
  const response = await fetch(url, {
    headers: { accept, "user-agent": "TrySomethingDifferent-menu-refresh/1.0" },
    signal: AbortSignal.timeout(18_000),
  });
  if (!response.ok) throw new Error(`HTTP ${response.status}`);
  return response;
}

const publicHtml = async (url) => (await publicResponse(url)).text();

function isText(value) {
  return typeof value === "string" && value.trim().length > 0;
}

function isHttps(value) {
  try { return new URL(value).protocol === "https:"; } catch { return false; }
}

function validateCatalog(catalog) {
  if (!Number.isSafeInteger(catalog.version) || catalog.version < 1 || !catalog.items?.length) {
    throw new Error("菜单版本或商品列表无效");
  }
  const ids = new Set();
  const titles = new Set();
  for (const item of catalog.items) {
    if (!/^chain_[a-z0-9_]+$/.test(item.id) || ids.has(item.id)) {
      throw new Error(`商品 ID 无效或重复（${item.id}）`);
    }
    ids.add(item.id);
    const titleKey = item.brand + " / " + item.title;
    if (titles.has(titleKey)) throw new Error(`重复商品（${titleKey}）`);
    titles.add(titleKey);
    const unknownPrice = item.minPrice == null && item.maxPrice == null;
    const validBudget = Number.isInteger(item.minPrice) && Number.isInteger(item.maxPrice) &&
      item.minPrice >= 0 && item.maxPrice >= item.minPrice;
    if (!categories.has(item.category) ||
        ![item.title, item.brand, item.mapKeyword, item.change, item.firstStep, item.primaryTag, item.theme, item.menuLabel].every(isText) ||
        !isHttps(item.sourceUrl) || !/^\d{4}-\d{2}-\d{2}$/.test(item.verifiedOn) ||
        !["SAFE", "DIFFERENT", "BOLD"].includes(item.novelty) || !Number.isInteger(item.minutes) || item.minutes <= 0 ||
        [item.priceHistorical, item.menuArchived].some((flag) => flag != null && typeof flag !== "boolean") ||
        !Array.isArray(item.dietTags) || !item.dietTags.every(isText) || (!unknownPrice && !validBudget)) {
      throw new Error(`无效菜单条目（${item.id}）`);
    }
    if (item.menuPriceFen != null &&
        (!Number.isSafeInteger(item.menuPriceFen) || item.menuPriceFen <= 0 ||
         item.minPrice !== Math.floor(item.menuPriceFen / 100) ||
         item.maxPrice !== Math.ceil(item.menuPriceFen / 100))) {
      throw new Error(`价格和预算范围不一致（${item.id}）`);
    }
  }
}

function serializeCatalog(catalog) {
  const fields = [
    ["id", "title", "brand", "category"],
    ["change"],
    ["firstStep"],
    ["primaryTag", "theme", "novelty", "minutes"],
    ["minPrice", "maxPrice", "menuPriceFen", "dietTags"],
    ["mapKeyword", "sourceUrl", "verifiedOn", "menuLabel"],
  ];
  const fieldSet = new Set(fields.flat());
  const records = catalog.items.map((item) => {
    const lines = [...fields, Object.keys(item).filter((key) => !fieldSet.has(key))]
      .map((line) => line.filter((key) => Object.hasOwn(item, key)).map((key) => {
        const value = item[key];
        const json = Array.isArray(value) ? `[${value.map((entry) => JSON.stringify(entry)).join(", ")}]`
          : JSON.stringify(value);
        return `${JSON.stringify(key)}: ${json}`;
      }).join(", "))
      .filter(Boolean);
    return "    {\n      " + lines.join(",\n      ") + "\n    }";
  });
  return "{\n  \"version\": " + catalog.version + ",\n  \"items\": [\n" + records.join(",\n") + "\n  ]\n}\n";
}

function makeItem(source, listing, previous) {
  const { title, priceFen } = listing;
  const isMeal = source.category === "MEAL";
  const mapKeyword = previous?.mapKeyword ?? source.brand;
  const firstStep = `在${source.brand}菜单里找「${title}」，核对门店供应和规格后再点单。`;
  const priceHistorical = source.priceHistorical ?? previous?.priceHistorical;
  const menuArchived = source.menuArchived ?? previous?.menuArchived;
  const item = {
    id: source.id,
    title,
    brand: source.brand,
    category: source.category,
    change: source.change,
    firstStep,
    primaryTag: source.primaryTag,
    theme: source.brand,
    novelty: previous?.novelty ?? (source.primaryTag === "清鲜" ? "SAFE" : "DIFFERENT"),
    minutes: previous?.minutes ?? (isMeal ? 20 : 10),
    minPrice: priceFen == null ? null : Math.floor(priceFen / 100),
    maxPrice: priceFen == null ? null : Math.ceil(priceFen / 100),
    menuPriceFen: priceFen,
    dietTags: source.dietTags,
    mapKeyword,
    sourceUrl: source.sourceUrl,
    verifiedOn: previous?.verifiedOn ?? checkedOn,
    menuLabel: listing.menuLabel ?? source.menuLabel,
    ...(priceHistorical != null ? { priceHistorical } : {}),
    ...(menuArchived != null ? { menuArchived } : {}),
  };
  const changed = Object.entries(item).some(([key, value]) => JSON.stringify(previous?.[key]) !== JSON.stringify(value));
  return changed ? { ...item, verifiedOn: checkedOn } : previous;
}

async function discoverTea(address) {
  const model = linkedData(await publicHtml(address))
    .find((json) => json["@type"] === "ItemList" && Array.isArray(json.itemListElement));
  if (!model) throw new Error("没有读取到公开在售商品列表");
  const candidates = [];
  const seenUrls = new Set();
  for (const { item } of model.itemListElement) {
    if (!isHttps(item?.url)) continue;
    const productUrl = new URL(item.url);
    if (productUrl.origin !== address.origin || !/^\/products\/[a-z0-9-]+$/i.test(productUrl.pathname) ||
        productUrl.search || productUrl.hash || seenUrls.has(productUrl.href)) continue;
    seenUrls.add(productUrl.href);
    try {
      await pause(requestIntervalMs);
      const listing = readTea(await publicHtml(productUrl), productUrl.href);
      candidates.push({ ...listing, sourceUrl: productUrl.href, verifiedOn: checkedOn, menuLabel: teaMenuLabel });
    } catch (error) {
      console.error(`略过 ${item.name}（${error.message}）`);
    }
  }
  return candidates;
}

async function discoverMenu(url) {
  const address = new URL(url);
  let candidates;
  if (address.href === ikeaMenu) {
    candidates = [...ikeaCards(await publicHtml(address)).values()].filter(Boolean)
      .map((listing) => ({ ...listing, brand: "宜家餐厅", sourceUrl: ikeaMenu, verifiedOn: checkedOn, menuLabel: ikeaMenuLabel }));
  } else if (address.origin === "https://www.nckfhsm.com" && !address.username && !address.password &&
      /^\/brands\/[a-z0-9-]+\/menu\/available$/.test(address.pathname) && !address.hash &&
      (!address.search || /^\?page=[1-9]\d?$/.test(address.search))) {
    candidates = await discoverTea(address);
  } else {
    throw new Error("请使用中国大陆饮品在售列表或宜家中国官方菜单链接");
  }
  if (!candidates.length) throw new Error("没有找到可核对的人民币单品价");
  console.log(JSON.stringify(candidates, null, 2));
}

async function refresh(catalog, original, dryRun, selectedSources) {
  const articles = new Map();
  let ikea;
  const byId = new Map(catalog.items.map((item) => [item.id, item]));
  const errors = [];
  let added = 0;
  let updated = 0;
  let preserved = 0;
  for (const source of selectedSources) {
    try {
      const address = source.receiptUrl ?? source.sourceUrl;
      if (!articles.has(address)) {
        // Pace distinct requests and reuse a shared source page across its dishes.
        await pause(requestIntervalMs);
        articles.set(address, source.receiptUrl
          ? publicResponse(address, "image/jpeg").then((response) => response.arrayBuffer())
          : publicHtml(address));
      }
      const html = await articles.get(address);
      if (source.parser === "ikea" && !ikea) ikea = ikeaCards(html);
      let listing;
      switch (source.parser) {
        case "tea": listing = readTea(html, source.sourceUrl, source.brand); break;
        case "ikea": listing = ikea.get(source.title); break;
        case "menuSnapshot": listing = readMenuSnapshot(html, source); break;
        case "pizzaHut": listing = readPizzaHut(html, source); break;
        case "listed": listing = readListedDish(html, source); break;
        case "report": listing = readReport(html, source); break;
        case "photoReceipt": listing = readPhotoReceipt(html, source); break;
        default: throw new Error("未配置菜单来源解析器");
      }
      if (!listing) throw new Error("官方菜单缺少对应商品的唯一人民币价目");
      const previous = byId.get(source.id);
      const item = makeItem(source, listing, previous);
      if (!previous) added++;
      else if (item !== previous) updated++;
      byId.set(source.id, item);
    } catch (error) {
      if (byId.has(source.id)) preserved++;
      errors.push(`${source.brand} / ${source.title ?? source.id}  ${error.message}`);
    }
  }
  if (errors.length === selectedSources.length) {
    throw new Error(`本次所有菜单来源均无法核对，菜单文件保持原样\n${errors.join("\n")}`);
  }
  if (errors.length) {
    console.error(`${errors.length} 项本次无法核对，保留 ${preserved} 项原价及核验日期，跳过 ${errors.length - preserved} 项新增候选\n${errors.join("\n")}`);
  }
  if (added + updated === 0) {
    console.log(`本次核对 ${selectedSources.length - errors.length} 项，有效价目无变化，目录 ${catalog.items.length} 项，版本 ${catalog.version}`);
    return;
  }
  const next = { version: catalog.version + 1, items: [...byId.values()] };
  validateCatalog(next);
  if (!dryRun) {
    const pending = `${asset}.${process.pid}.tmp`;
    await writeFile(pending, serializeCatalog(next), { flag: "wx" });
    try {
      if (await readFile(asset, "utf8") !== original) throw new Error("菜单文件已被其他操作修改，请重新运行");
      await rename(pending, asset);
    } catch (error) {
      await unlink(pending);
      throw error;
    }
  }
  console.log(`本次核对 ${selectedSources.length - errors.length} 项，${dryRun ? "预计新增" : "新增"} ${added} 项，更新 ${updated} 项，共 ${next.items.length} 项，菜单版本 ${next.version}`);
}

try {
  const [option, argument, ...rest] = process.argv.slice(2);
  if (option === "--discover" && argument && !rest.length) {
    await discoverMenu(argument);
  } else if ((!argument && [undefined, "--check", "--dry-run"].includes(option)) ||
      (option === "--brand" && argument && (!rest.length || (rest.length === 1 && rest[0] === "--dry-run")))) {
    const original = await readFile(asset, "utf8");
    const catalog = JSON.parse(original);
    validateCatalog(catalog);
    if (option === "--check") console.log(`菜单版本 ${catalog.version}，${catalog.items.length} 项通过校验`);
    else {
      const selectedSources = option === "--brand" ? sources.filter((source) => source.brand === argument) : sources;
      if (!selectedSources.length) throw new Error(`未配置品牌来源（${argument}）`);
      await refresh(catalog, original, option === "--dry-run" || rest[0] === "--dry-run", selectedSources);
    }
  } else {
    throw new Error("用法  node tools/refresh-chain-menu.mjs [--check | --dry-run | --brand 品牌 [--dry-run] | --discover 公开菜单URL]");
  }
} catch (error) {
  console.error(error.message);
  process.exitCode = 1;
}
