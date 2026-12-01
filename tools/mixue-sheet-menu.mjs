export function mixueSheetMenu(menuSheet) {
  return menuSheet("蜜雪冰城", "mixue", "FRUIT_TEA", "mixue-menu",
    "ad3e85d4005682aa9bfdf526689ac1ea958a431cde29a22ef11372efb9af8f1a", [
      ["taro_grape", "芋圆葡萄", "葡萄香", "想尝葡萄风味搭配芋圆，可以找这杯。"],
      ["fresh_orange", "棒打鲜橙", "鲜橙香", "想喝有鲜橙风味的果饮，可以按这个名字找。"],
    ]).map((source) => ({
      ...source,
      menuLabel: "用户提供的蜜雪冰城门店菜单海报 · 大杯品名参考，门店现价待核对",
    }));
}
