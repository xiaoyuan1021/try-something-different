export function storeSheetMenu(menuSheet) {
  return [
    ...menuSheet("茶百道", "chabaidao", "FRUIT_TEA", "chabaidao-menu",
      "6918ee2912ab57368493cdc44b621ddcaa025cd7e11dced5ce44d3536cb14d6d", [
        ["mulberry_yogurt_shake", "活菌·桑葚酸奶昔", "桑葚酸奶昔", "想喝桑葚风味的酸奶昔，可以对照门店图里的这款。", ["含蛋奶"]],
        ["strawberry_milk_jelly", "草莓奶冻", "草莓奶冻", "想喝加奶冻的草莓饮，可以找图里这款。", ["含蛋奶"]],
      ]),
    ...menuSheet("爷爷不泡茶", "grandpa", "FRUIT_TEA", "yeye-menu",
      "a3f1643dcfde89af1f6cb842fcae262defc61ee43d9a15c1352231579bb3f3a4", [
        ["lychee_rice_brew", "荔枝冰酿", "荔枝米酿", "想尝荔枝配米酿，可以按图中的完整品名找。"],
      ]),
    ...menuSheet("爷爷不泡茶", "grandpa", "MILK_TEA", "yeye-menu",
      "a3f1643dcfde89af1f6cb842fcae262defc61ee43d9a15c1352231579bb3f3a4", [
        ["kongshan_gardenia", "空山栀子", "栀子轻乳茶", "想试栀子花香的轻乳茶时，可以看看这款。", ["含蛋奶"]],
      ]),
  ].map((source) => ({
    ...source,
    menuLabel: `用户提供的${source.brand}门店菜单照片 · 品名参考，供应及现价待核对`,
  }));
}
