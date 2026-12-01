// Anchored to the supplied menu image already published with v0.11.0.
const sheetId = "yeye-guide";
const sheetSha256 = "ed8796b68d8436f818f92e6e38a6ea536f13e8d7e1d68db87e046dff8ebc1b80";

export function grandpaSheetSources(menuSheet) {
  return [
    ...menuSheet("爷爷不泡茶", "grandpa", "MILK_TEA", sheetId, sheetSha256, [
      ["xianning_osmanthus", "咸宁桂花", "桂花香", "喜欢桂花、碧螺春和牛奶的搭配，可以看看咸宁桂花。", ["含蛋奶"]],
      ["red_apple", "红苹果", "苹果奶香", "想喝苹果和牛奶调在一起的口味，可以找红苹果。", ["含蛋奶"]],
      ["rich_matcha_white_orchid", "满分浓抹白兰", "抹茶", "想尝浓抹茶配白兰风味，可以按这个全名点。", ["含蛋奶"]],
      ["pink_guava", "美美芭乐", "芭乐奶香", "想喝加入牛奶和奶盖的芭乐茶饮，可以先看看供应。", ["含蛋奶"]],
      ["fresh_strawberry_qingshan", "鲜草莓青山", "草莓抹茶", "想尝鲜草莓配抹茶和牛奶，可以看看这一款。", ["含蛋奶"]],
    ]),
    ...menuSheet("爷爷不泡茶", "grandpa", "FRUIT_TEA", sheetId, sheetSha256, [
      ["apple_rice_brew", "苹果冰酿", "苹果米酿", "喜欢苹果和米酿的搭配，可以先确认门店供应。"],
      ["fresh_strawberry_rice_brew", "鲜草莓冰酿", "草莓米酿", "想试鲜草莓配米酿，可以对照菜单找鲜草莓冰酿。"],
      ["white_orchid_green_grape", "白兰青提", "青提花香", "想尝白兰茶香配青提，可先确认门店是否供应。"],
      ["first_love_rose_green_grape", "初恋玫瑰青提", "青提玫瑰", "喜欢青提果肉搭配花香，可以看看初恋玫瑰青提。"],
      ["hand_pounded_peach", "手捣桃桃", "蜜桃香", "想喝蜜桃配柠檬的酸甜味道，可以看看手捣桃桃。"],
      ["apple_pomelo_fresh_tea", "苹果香柚鲜茶", "苹果香柚", "想换成苹果和香柚的果茶口味，可先问门店供应。"],
      ["fresh_strawberry_jasmine", "鲜草莓茉莉", "草莓茉莉", "想喝鲜草莓和茉莉茶的酸甜搭配，可以看这款。"],
    ]),
  ];
}
