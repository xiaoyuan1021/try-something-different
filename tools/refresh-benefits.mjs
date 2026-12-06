import { readFile, rename, rm, writeFile } from "node:fs/promises";
import { pathToFileURL } from "node:url";

const catalog = new URL("../app/src/main/assets/deals.json", import.meta.url);
const instance = "https://radar.zichuanlan.top";
export const feed = `${instance}/api/items?preset=all&kind=freebie&unexpired=1&maxAgeDays=7&merge=0`;
const snapshotSize = 60;
const pageSize = 200;
const text = value => typeof value === "string" ? value.trim() : "";

function httpsLink(value) {
  try {
    const url = new URL(value);
    return /^https:\/\//i.test(value) && !/[\s\\]/u.test(value) && !!url.hostname && !url.username && !url.password;
  } catch {
    return false;
  }
}

const timestamp = value => typeof value === "string" && /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(\.\d+)?(Z|[+-]\d{2}:\d{2})$/i.test(value) &&
  Number.isFinite(Date.parse(value));
const keyOf = item => JSON.stringify([item.source_id, item.external_id]);

function isoTime(value) {
  if (typeof value !== "string") return null;
  const iso = value[10] === " " ? value.replace(" ", "T") + "Z" : value;
  return timestamp(iso) ? new Date(iso).toISOString() : null;
}

function validItem(item) {
  return item?.kind === "freebie" && item.status === "active" && typeof item.obtain === "string" &&
    [item.source_id, item.external_id, item.title, item.category].every(value => text(value)) &&
    httpsLink(item.url) && timestamp(item.published_at) && (item.expires_at == null || timestamp(item.expires_at)) &&
    typeof item.summary === "string" && Array.isArray(item.codes) && item.codes.every(code => text(code));
}

function validDirectory(rows, id, label) {
  return Array.isArray(rows) && rows.length > 0 && rows.every(row => text(row?.[id]) && text(row?.[label])) &&
    new Set(rows.map(row => row[id])).size === rows.length;
}

export function validateCatalog(snapshot) {
  if (snapshot?.feed !== feed || !timestamp(snapshot.fetchedAt) || !validDirectory(snapshot.sources, "id", "name") ||
      !validDirectory(snapshot.categories, "key", "label") || !Array.isArray(snapshot.groups) ||
      !snapshot.groups.every(group => text(group?.label) && Array.isArray(group.categories) && group.categories.every(text)) ||
      !Array.isArray(snapshot.items) || !snapshot.items.every(validItem) ||
      new Set(snapshot.items.map(keyOf)).size !== snapshot.items.length) {
    throw new Error("随包快照缺少有效的 freebie-radar 福利、来源目录或采集时间");
  }
}

async function getJson(url, request) {
  const response = await request(url, {
    redirect: "error", signal: AbortSignal.timeout(30_000),
    headers: { Accept: "application/json", "User-Agent": "TrySomethingDifferent/FreebieRadar" },
  });
  if (!response.ok) throw new Error(`资源雷达返回 HTTP ${response.status}`);
  if (!response.body) throw new Error("资源雷达返回空响应");
  const chunks = [];
  let size = 0;
  for await (const chunk of response.body) {
    size += chunk.byteLength;
    if (size > 2_000_000) throw new Error("资源雷达单页超过读取范围");
    chunks.push(chunk);
  }
  return JSON.parse(Buffer.concat(chunks).toString("utf8"));
}

function snapshotItem(row) {
  if (!row) return null;
  const item = {
    source_id: row.source_id, external_id: row.external_id, title: text(row.title), url: row.url,
    kind: row.kind, status: row.status, category: row.category, obtain: text(row.obtain),
    published_at: isoTime(row.published_at) ?? isoTime(row.first_seen_at),
    expires_at: isoTime(row.expires_at) ?? row.expires_at ?? null,
    summary: text(row.ai?.reason) || text(row.summary).slice(0, 300),
    codes: Array.isArray(row.codes) ? row.codes.filter(code => text(code)) : [],
  };
  if (!validItem(item)) return null;
  item.url = new URL(item.url).href;
  return item;
}

async function collectItems(request) {
  const items = new Map();
  let offset = 0;
  let total = Infinity;
  do {
    const page = await getJson(`${feed}&limit=${pageSize}&offset=${offset}`, request);
    if (!Array.isArray(page.items) || page.offset !== offset || !Number.isInteger(page.total) ||
        page.total < page.items.length || page.items.length > pageSize ||
        (offset < page.total && !page.items.length)) throw new Error("资源雷达分页响应异常");
    const rows = page.items.map(snapshotItem).filter(Boolean);
    if (page.items.length && !rows.length) throw new Error("无法读取福利条目，已保留原快照");
    for (const item of rows) items.set(keyOf(item), item);
    total = Math.min(total, page.total);
    offset += page.items.length;
  } while (offset < total);
  return [...items.values()];
}

// Round-robin across categories so one high-volume source cannot crowd out the offline selection.
function offlineSelection(items) {
  const groups = new Map();
  for (const item of items) {
    if (!groups.has(item.category)) groups.set(item.category, []);
    groups.get(item.category).push(item);
  }
  const selected = new Set();
  for (let index = 0; selected.size < Math.min(snapshotSize, items.length); index++) {
    for (const group of groups.values()) {
      if (group[index]) selected.add(group[index]);
      if (selected.size === snapshotSize) break;
    }
  }
  return items.filter(item => selected.has(item));
}

export async function collectSnapshot(request = fetch) {
  const [items, sources, taxonomy] = await Promise.all([
    collectItems(request), getJson(`${instance}/api/sources`, request), getJson(`${instance}/api/taxonomy`, request),
  ]);
  const snapshot = {
    feed, fetchedAt: new Date().toISOString(),
    sources: sources.sources.map(({ id, name }) => ({ id, name })),
    categories: taxonomy.categories.map(({ key, label, desc }) => ({ key, label, desc })),
    groups: taxonomy.groups.map(({ label, categories }) => ({ label, categories })),
    items: offlineSelection(items),
  };
  validateCatalog(snapshot);
  return snapshot;
}

if (process.argv[1] && pathToFileURL(process.argv[1]).href === import.meta.url) {
  try {
    const [mode = "--dry-run", ...rest] = process.argv.slice(2);
    if (rest.length || !["--check", "--dry-run", "--discover", "--write"].includes(mode)) {
      throw new Error("用法  node tools/refresh-benefits.mjs [--check | --dry-run | --discover | --write]");
    }
    const snapshot = mode === "--check" ? JSON.parse(await readFile(catalog, "utf8")) : await collectSnapshot();
    validateCatalog(snapshot);
    if (mode === "--write") {
      const temp = new URL(`deals.${process.pid}.tmp`, catalog);
      try {
        await writeFile(temp, `${JSON.stringify(snapshot, null, 2)}\n`, { encoding: "utf8", flag: "wx" });
        await rename(temp, catalog);
      } finally {
        await rm(temp, { force: true });
      }
    }
    if (mode === "--discover") console.log(JSON.stringify(snapshot.items, null, 2));
    console.log(`Freebie Radar · ${snapshot.items.length} 条福利 · 快照 ${snapshot.fetchedAt}`);
  } catch (error) {
    console.error(error.message);
    process.exitCode = 1;
  }
}
