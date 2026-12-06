import test from "node:test";
import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import { collectSnapshot, feed, validateCatalog } from "./refresh-benefits.mjs";

const bundled = JSON.parse(await readFile(new URL("../app/src/main/assets/deals.json", import.meta.url), "utf8"));
const entry = {
  source_id: "v2ex-free", external_id: "82", title: "免费工具", url: "https://www.v2ex.com/t/82",
  kind: "freebie", status: "active", category: "software", obtain: "conditional",
  first_seen_at: "2026-12-04T01:00:00Z", expires_at: "2026-12-30 12:00:00", ai: { reason: "注册可领" }, codes: ["FREE"],
};

function radarResponse(page, seen = []) {
  return async (url, options) => {
    assert.equal(options.redirect, "error");
    seen.push(url);
    const parsed = new URL(url);
    assert.equal(parsed.origin, "https://radar.zichuanlan.top");
    if (parsed.pathname === "/api/sources") return Response.json({ sources: [{ id: "v2ex-free", name: "V2EX 免费赠送" }] });
    if (parsed.pathname === "/api/taxonomy") return Response.json({
      categories: [{ key: "software", label: "软件授权", desc: "正版授权 / 限免" }],
      groups: [{ label: "福利与交易", categories: ["software"] }],
    });
    assert.equal(parsed.pathname, "/api/items");
    assert.equal(parsed.searchParams.get("kind"), "freebie");
    assert.equal(parsed.searchParams.get("preset"), "all");
    return Response.json(typeof page === "function" ? page(parsed) : page);
  };
}

test("packaged catalog is a traceable Radar snapshot, including before the first sync", () => {
  validateCatalog(bundled);
  assert.equal(bundled.feed, feed);
  assert.throws(() => validateCatalog([{ id: "legacy", evidence: "OFFICIAL" }]));
  assert.throws(() => validateCatalog({ ...bundled, feed: "https://elsewhere.example/api/items" }));
});

test("build preview and write collect only the public Radar feed and its directories", async () => {
  const seen = [];
  const rows = [entry, entry, { ...entry, external_id: "83", category: "lottery", obtain: "lottery" }, { ...entry, kind: "news" },
    { ...entry, url: "https://name@www.v2ex.com/t/82" }, { ...entry, url: "javascript:alert(1)" }];
  const snapshot = await collectSnapshot(radarResponse({ offset: 0, total: rows.length, items: rows }, seen));
  assert.equal(seen.length, 3);
  assert.equal(snapshot.sources[0].name, "V2EX 免费赠送");
  assert.equal(snapshot.categories[0].label, "软件授权");
  assert.equal(snapshot.groups[0].label, "福利与交易");
  assert.equal(snapshot.items.length, 2);
  assert.equal(snapshot.items[0].published_at, "2026-12-04T01:00:00.000Z");
  assert.equal(snapshot.items[0].expires_at, "2026-12-30T12:00:00.000Z");
  assert.equal(snapshot.items[0].summary, "注册可领");
  assert.deepEqual(snapshot.items[0].codes, ["FREE"]);
  assert.throws(() => validateCatalog({ ...snapshot, items: [snapshot.items[0], snapshot.items[0]] }));
});

test("empty channel is valid while a broken response cannot replace the last good snapshot", async () => {
  const empty = await collectSnapshot(radarResponse({ offset: 0, total: 0, items: [] }));
  assert.deepEqual(empty.items, []);
  for (const page of [{}, { offset: 0, total: 1, items: [] }, { offset: 0, total: 1, items: [{}] }]) {
    await assert.rejects(collectSnapshot(radarResponse(page)));
  }
  await assert.rejects(collectSnapshot(async () => new Response("", { status: 503 })), /503/);
});

test("rare categories from later pages remain available on first offline launch", async () => {
  const popular = Array.from({ length: 80 }, (_, id) => ({ ...entry, external_id: String(id) }));
  const rare = { ...entry, external_id: "rare", category: "offline" };
  const snapshot = await collectSnapshot(radarResponse(url => {
    const offset = Number(url.searchParams.get("offset"));
    return { offset, total: 81, items: offset === 0 ? popular : [rare] };
  }));
  assert.equal(snapshot.items.length, 60);
  assert(snapshot.items.some(item => item.external_id === "rare"));
});
