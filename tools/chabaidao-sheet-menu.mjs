export function chabaidaoSheetMenu(menuSheet) {
  const fromSheet = (sheetId, digest, categories) => Object.entries(categories).flatMap(([category, entries]) =>
    menuSheet("茶百道", "chabaidao", category, sheetId, digest, entries).map((source) => ({
      ...source,
      menuLabel: source.id === "chain_chabaidao_lychee_ice_milk"
        ? "用户提供的茶百道口味测评图鉴 · 品牌曾公告下架"
        : "用户提供的茶百道口味测评图鉴 · 门店供应及现价待核对",
      // The brand announced a seasonal withdrawal; keep the original linked in the catalog.
      ...(source.id === "chain_chabaidao_lychee_ice_milk" ? { menuArchived: true } : {}),
    })));

  return [
    ...fromSheet("chabaidao-01", "5ee3665ad1a07cd5e08b296e4f31385882b05ca562695d2b09141902dbb649dd", {
      FRUIT_TEA: [
        ["orange_yogurt_ice", "鲜橙粒酸奶冰", "鲜橙酸奶", "想喝鲜橙配酸奶的冰饮，可以留意这款。", ["含蛋奶"]],
        ["orange_iced_tea", "鲜橙角冰茶", "鲜橙冰茶", "喜欢柑橘果香，可以从这杯橙味冰茶看起。"],
        ["matcha_yuzu_ice", "抹茶柚子冰", "抹茶与柚子", "想试试抹茶配柚子，可以按这个名字找。"],
        ["wampee_ice_milk", "真香黄皮冰奶", "黄皮果香", "更想尝黄皮的酸香，可以看看这款果味冰奶。", ["含蛋奶"]],
        ["lemon_ice_milk_tart", "柠檬冰奶（冰爽果酸版）", "果酸柠檬", "偏爱明显的柠檬果酸时，认准冰爽果酸版。", ["含蛋奶"]],
        ["lemon_ice_milk_light", "柠檬冰奶（轻盈柠香版）", "清香柠檬", "想试茶香更明显的柠檬冰奶，可以找轻盈柠香版。", ["含蛋奶"]],
        ["jasmine_watermelon_ice_liter", "鲜榨茉莉西瓜冰（1L装）", "茉莉与西瓜", "想喝大杯的茉莉西瓜冰，可以核对门店的1升规格。"],
        ["super_watermelon_liter", "超级大瓜（1L装）", "大杯西瓜", "想找超级大瓜时，可以先核对门店的1升规格。"],
        ["wheatgrass_ice_milk", "小麦草冰奶", "草本冰奶", "想喝带草本清香的冰奶，可以看看小麦草这一杯。", ["含蛋奶"]],
        ["jasmine_grape_ice_milk", "茉莉葡萄冰奶", "葡萄茉莉", "想喝葡萄和茉莉风味的冰奶时，可以找这款。", ["含蛋奶"]],
        ["melon_ice_milk", "蜜瓜冰奶", "蜜瓜冰奶", "喜欢瓜果香的话，可以看看蜜瓜口味的冰奶。", ["含蛋奶"]],
        ["lychee_ice_milk", "荔枝冰奶", "荔枝冰奶", "曾随荔枝产季供应，茶百道曾公告自2026年7月10日起陆续下架。", ["含蛋奶"]],
      ],
      COFFEE: [
        ["ethiopia_gesha_americano", "埃塞瑰夏美式", "瑰夏美式", "想尝埃塞瑰夏系列，偏好美式时可以看这款。"],
        ["ethiopia_gesha_latte", "埃塞瑰夏拿铁", "瑰夏拿铁", "想找瑰夏系列的拿铁时，可以按这个名字找。"],
        ["gesha_apple_americano", "瑰夏苹果流沙美式", "苹果美式", "想喝苹果风味的瑰夏咖啡，可以看流沙美式。"],
        ["gesha_apple_ice_milk_latte", "瑰夏苹果冰奶拿铁", "苹果冰奶拿铁", "想尝苹果冰奶搭配瑰夏咖啡，可以看这款拿铁。"],
        ["citron_iced_coffee", "电解质佛手冰咖", "佛手冰咖", "想试佛手风味的冰咖，可以按这个名字找。"],
        ["coconut_latte_light", "生椰拿铁（清爽版）", "清爽椰香", "想喝清爽版生椰拿铁时，留意菜单上的版本标注。"],
        ["pistachio_cloud_latte", "开心果云顶拿铁", "开心果拿铁", "偏好开心果搭配拿铁，可以看看云顶这一杯。"],
        ["pistachio_coconut_americano", "开心果香椰美式", "开心果香椰", "想喝开心果配椰香的美式，可以看看这款。"],
      ],
    }),
    ...fromSheet("chabaidao-02", "73876a2c295672413f4dcf3b38d1bf402d5bdef97778e66a2507508c28d57b32", {
      COFFEE: [
        ["americano", "美式", "美式咖啡", "想从基础款咖啡试起，可以先看美式。"],
        ["fresh_orange_c_americano", "鲜果橙C美式", "鲜橙美式", "想让美式带一点鲜橙果香，可以看这一款。"],
        ["fresh_orange_c_latte", "鲜果橙C拿铁", "鲜橙拿铁", "想喝鲜橙风味的拿铁，可以看鲜果橙C系列。"],
        ["fresh_milk_latte", "鲜牛乳拿铁", "鲜牛乳拿铁", "想点鲜牛乳拿铁时，可以在这页对照杯型。", ["含蛋奶"]],
        ["vanilla_ice_cream_latte", "香草冰淇淋拿铁", "香草拿铁", "想喝配香草冰淇淋的拿铁，可以看这款。", ["含蛋奶"]],
        ["coconut_latte", "生椰拿铁", "生椰拿铁", "想喝经典生椰拿铁时，可以看这款。"],
        ["lemon_sparkling_americano_liter", "1升柠没事气泡美式", "青柠气泡咖啡", "想选大杯青柠气泡咖啡，可以认准1升规格。"],
        ["watermelon_sparkling_americano_liter", "1升爱吃瓜气泡美式", "西瓜气泡咖啡", "想喝西瓜风味的气泡美式，可以先核对1升规格。"],
        ["kale_avocado_latte", "羽衣甘蓝牛油果拿铁", "牛油果拿铁", "想尝羽衣甘蓝搭牛油果的拿铁，可以看这款咖啡。"],
      ],
      FRUIT_TEA: [
        ["super_fruit_tea", "超级杯水果茶", "水果茶", "想喝一杯混合水果茶，可以找超级杯。"],
        ["citron_lemonade_liter", "佛手柠檬水（1L装）", "大杯柠檬水", "想拿大杯佛手柠檬水，可以先确认1升规格。"],
        ["citron_lemonade", "佛手柠檬水", "佛手柠檬水", "想喝佛手和柠檬的组合，可以先看常规款。"],
        ["wheatgrass_fruit_drink", "清体小麦草", "小麦草与果香", "想试草本配果香，可以找这款小麦草饮品。"],
        ["sour_papaya_green_mango", "酸木瓜青芒嘢", "酸木瓜与青芒", "偏爱青芒的酸香，可以找酸木瓜系列的青芒款。"],
        ["sour_papaya_amla", "酸木瓜油柑嘢", "酸木瓜与油柑", "想试油柑风味，可以找酸木瓜系列的油柑款。"],
        ["sour_papaya_wampee", "酸木瓜黄皮嘢", "酸木瓜与黄皮", "想尝黄皮的果香，可以找酸木瓜系列的黄皮款。"],
        ["gardenia_lemon_tea", "栀兰柠檬茶", "柠檬与花香", "想喝带花香的柠檬茶，可以看栀兰这一杯。"],
        ["hibiscus_plum_lemon_tea", "洛神梅子柠檬茶", "洛神与梅子", "想尝洛神、梅子和柠檬的组合，可以看这款。"],
        ["green_plum_iced_tea", "青梅冰茶", "青梅冰茶", "偏爱青梅风味，可以看看这款冰茶。"],
      ],
    }),
    ...fromSheet("chabaidao-03", "c518e01720a8a1480c89c0480f79c7a62c9eed8512e41917b418555efe8afd9d", {
      FRUIT_TEA: [
        ["grape_jelly", "葡萄冻冻", "葡萄冻冻", "想喝带冻冻的葡萄饮，可以看看这款。"],
        ["passion_pineapple_cold", "百香果凤梨（冷饮）", "百香果凤梨", "想喝冰爽的百香果凤梨，点单时找冷饮版。"],
        ["passion_pineapple_hot", "百香果凤梨（热饮）", "温热果饮", "想喝温热的百香果凤梨，点单时找热饮版。"],
        ["extra_mango_pomelo", "多芒杨枝甘露", "多芒果香", "想点图鉴里的多芒版本，可以认准完整品名。"],
        ["grape_ice_blend", "葡萄冰浆", "葡萄冰浆", "想把葡萄果饮换成冰浆口感，可以看看这款。"],
        ["avocado_kale", "牛油果羽衣甘蓝", "牛油果与羽衣甘蓝", "想试牛油果配羽衣甘蓝的饮品，可以找这一杯。"],
        ["citron_ice_cream_tea", "佛手冰淇淋", "佛手冰淇淋茶", "想尝佛手配冰淇淋和茶底的喝法，可以看看这款。", ["含蛋奶"]],
      ],
      MILK_TEA: [
        ["double_scoop_black_tea", "双球冰淇淋红茶", "冰淇淋红茶", "想喝红茶配冰淇淋，可以留意标明双球的这款。", ["含蛋奶"]],
        ["vanilla_matcha_ice", "香草抹茶冰", "抹茶冰饮", "想尝加了香草风味的抹茶冰，可以找这一款。"],
      ],
    }),
  ];
}
