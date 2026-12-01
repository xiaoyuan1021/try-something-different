const sheetId = "homestyle-menu";
const sheetSha256 = "e929815503e128d19c71949f49afd2977553ccf5656a7126741649f39c28981a";

export function homestyleSheetMenu(menuSheet) {
  const items = menuSheet("老乡鸡", "laoxiangji", "MEAL", sheetId, sheetSha256, [
    ["garlic_scape_pork_slivers", "蒜黄炒肉丝", "咸香", "想吃蒜黄搭配肉丝，可以看看这道带辣味的炒菜。", ["含肉", "辣"]],
    ["chestnut_braised_chicken", "金秋板栗烧鸡", "板栗烧鸡", "想吃带板栗的烧鸡，可以先问门店当餐的供应。", ["含肉", "辣"]],
    ["stir_fried_chicken_dice", "小炒鸡丁", "鸡丁小炒", "想单点一份鸡丁下饭，可以找菜牌上的小炒鸡丁。", ["含肉"]],
    ["broccoli_chicken_breast", "西兰花炒鸡胸肉", "西兰花", "想点一份鸡胸肉和西兰花搭配的炒菜，可以看看这道。", ["含肉"]],
    ["pineapple_sweet_sour_pork", "菠萝咕咾肉", "酸甜", "喜欢菠萝和酸甜肉菜搭配，可以看看这一款。", ["含肉"]],
    ["golden_broth_pickled_fish", "金汤酸菜鱼", "酸辣", "想要金汤里的酸菜和鱼，可以按菜牌全名找。", ["含肉", "辣"]],
    ["spicy_chicken_giblets", "香辣鸡杂", "香辣", "喜欢辣味明显的鸡杂，可以单点这道菜，再搭主食。", ["含肉", "辣"]],
    ["chicken_stock_spicy_fish", "鸡汁辣鱼", "香辣", "想点一道带辣味的鱼菜，可以看看鸡汁辣鱼。", ["含肉", "辣"]],
    ["chopped_chili_fish_head", "剁椒鱼头", "剁椒", "想吃剁椒鱼头，可先问门店当餐是否供应。", ["含肉", "辣"]],
    ["garlic_vermicelli_shrimp", "蒜蓉粉丝虾", "蒜香", "想吃虾和粉丝的搭配，可以找蒜蓉粉丝虾。", ["含肉"]],
  ]);
  return items.map((item) => ({
    ...item,
    menuLabel: "用户提供的老乡鸡门店菜牌照片 · 拍摄日期不详，门店现价待核对",
  }));
}
