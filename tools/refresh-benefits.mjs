import { readFile, rename, unlink, writeFile } from "node:fs/promises";

const asset = new URL("../app/src/main/assets/deals.json", import.meta.url);
const checkedOn = new Intl.DateTimeFormat("sv-SE", { timeZone: "Asia/Shanghai" }).format(new Date());

function supportedProbe(probe) {
  const url = new URL(probe.url);
  if (url.protocol !== "https:" || url.port || url.username || url.password || url.search || url.hash) return false;
  if (probe.release) return url.host === "api.github.com" && /^\/repos\/[\w.-]+\/[\w.-]+\/releases\/latest$/.test(url.pathname);
  return ((url.host === "api.github.com" && /^\/repos\/[\w.-]+\/[\w.-]+\/contents\/[\w./-]+$/.test(url.pathname)) ||
    (url.host === "education.github.com" && url.pathname === "/pack")) &&
    Array.isArray(probe.markers) && probe.markers.length > 0 && probe.markers.every((marker) => typeof marker === "string" && marker.trim());
}

function validate(items) {
  if (!Array.isArray(items) || !items.length || new Set(items.map((item) => item.id)).size !== items.length) {
    throw new Error("权益目录缺失或 ID 重复");
  }
  const monitored = items.filter((item) => item.probe);
  for (const item of monitored) {
    if (!item.digital || !item.benefit || !item.eligibility || !item.steps?.length || !item.sourceUrl ||
        !item.channelUrl || !/^\d{4}-\d{2}-\d{2}$/.test(item.checkedOn ?? "") || !supportedProbe(item.probe)) {
      throw new Error(`权益来源配置无效（${item.id}）`);
    }
  }
  if (!monitored.length) throw new Error("缺少可自动核对的公开权益");
  return monitored;
}

async function check(item) {
  const { probe } = item;
  const accept = probe.release ? "application/vnd.github+json" : new URL(probe.url).host === "api.github.com"
    ? "application/vnd.github.raw+json" : "*/*";
  const response = await fetch(probe.url, {
    headers: { accept, "user-agent": "TrySomethingDifferent-benefits-refresh" },
    redirect: "error",
    signal: AbortSignal.timeout(10_000),
  });
  if (!response.ok) throw new Error(`HTTP ${response.status}`);
  const body = await response.text();
  if (Buffer.byteLength(body, "utf8") > 1_500_000) throw new Error("公开资料超出读取范围");
  if (probe.release) {
    const result = JSON.parse(body);
    const apiRoot = probe.url.replace(/\/latest$/, "/");
    if (result.draft !== false || result.prerelease !== false || !result.url?.startsWith(apiRoot) ||
        !/^v?[0-9][A-Za-z0-9._+-]{0,38}$/.test(result.tag_name)) {
      throw new Error("未找到正式发布版本");
    }
    return { ...item, checkedOn, latestVersion: result.tag_name };
  }
  if (!probe.markers.every((marker) => body.toLowerCase().includes(marker.toLowerCase()))) {
    throw new Error("官方说明中找不到现有权益条款，等待人工核对");
  }
  return { ...item, checkedOn };
}

try {
  const args = process.argv.slice(2);
  const option = args[0];
  if (args.length > 1 || ![undefined, "--check", "--dry-run"].includes(option)) {
    throw new Error("用法  node tools/refresh-benefits.mjs [--check | --dry-run]");
  }
  const original = await readFile(asset, "utf8");
  const items = JSON.parse(original);
  const monitored = validate(items);
  if (option === "--check") {
    console.log(`${items.length} 条离线权益和线索通过检查，${monitored.length} 条可自动核对`);
  } else {
    const results = await Promise.allSettled(monitored.map(check));
    const verified = new Map();
    for (const [index, result] of results.entries()) {
      if (result.status === "fulfilled") {
        verified.set(result.value.id, result.value);
        if (result.value.latestVersion) console.log(`${result.value.id} ${result.value.latestVersion}`);
      } else console.error(`${monitored[index].id}  ${result.reason.message}`);
    }
    if (!verified.size) throw new Error("本次全部来源失败，保留原目录");
    const next = items.map((item) => verified.get(item.id) ?? item);
    if (option !== "--dry-run" && JSON.stringify(items) !== JSON.stringify(next)) {
      const pending = new URL(`./deals.json.${process.pid}.tmp`, asset);
      await writeFile(pending, JSON.stringify(next, null, 2) + "\n", { flag: "wx" });
      try {
        if (await readFile(asset, "utf8") !== original) throw new Error("权益目录已被另一次操作修改");
        await rename(pending, asset);
      } catch (error) {
        await unlink(pending);
        throw error;
      }
    }
    console.log(`成功核对 ${verified.size}/${monitored.length} 条公开权益，其他条目保留上次记录`);
  }
} catch (error) {
  console.error(error.message);
  process.exitCode = 1;
}
