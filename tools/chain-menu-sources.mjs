const teaBase = "https://www.nckfhsm.com/products/";
const ikeaMenu = "https://www.ikea.cn/cn/zh/landing-page/1e0d9f6a97d045d5b669126f8c8969fd/";
const weijiaReport = "https://www.jjckb.cn/20260731/7b64794b672846e8a52a5cc117febac7/c.html";

function tea(brand, prefix, category, entries) {
  return entries.map(([id, slug, primaryTag, change, dietTags]) => ({
    id: "chain_" + prefix + "_" + id,
    brand,
    category,
    primaryTag,
    change,
    dietTags: dietTags ?? (category === "MILK_TEA" ? ["含蛋奶"] : []),
    sourceUrl: teaBase + slug,
    parser: "tea",
    menuLabel: "公开饮品资料库参考价 · 中国大陆 · 默认规格",
  }));
}

const teas = [
  ...tea("蜜雪冰城", "mixue", "FRUIT_TEA", [
    ["lemonade", "bing-xian-ning-meng-shui-6", "果香", "想喝口酸甜解腻的饮料，可以选冰鲜柠檬水。"],
    ["passion_fruit", "man-bei-bai-xiang-guo-7", "果香", "试一杯百香果，喜欢有果肉的口感可以从这款入手。"],
    ["peach_oolong", "mi-tao-si-ji-chun", "果香", "用蜜桃的甜香搭配四季春茶。"],
    ["lemon_black_tea", "ning-meng-hong-cha-25269", "清爽", "想要柠檬的酸香，也想喝到更明显的红茶味。"],
  ]),
  ...tea("蜜雪冰城", "mixue", "MILK_TEA", [
    ["boba_milk_tea", "zhen-zhu-nai-cha-11", "奶香", "选一杯带珍珠的奶茶，想喝经典口味时容易点。"],
    ["rose_milk", "mei-gui-zhuang-nai-mi-xue-bing-cheng", "花香", "试试玫瑰花香和奶味的搭配。"],
    ["tiramisu_milk", "ti-la-mi-su-nai-cha-mi-xue-bing-cheng", "奶香", "想把下午茶当甜点时，可以试试提拉米苏风味。"],
  ]),
  ...tea("茶百道", "chabaidao", "MILK_TEA", [
    ["soy_oolong", "dou-ru-yu-qi-lin", "豆香", "想多尝一点豆乳香，就换成豆乳玉麒麟。"],
    ["jasmine_milk_tea", "mo-li-nai-lv-25380", "花香", "用茉莉花香换掉浓红茶底，口味更轻盈。"],
    ["apple_milk", "wei-na-si-ping-guo-nai-lv", "果香", "试试苹果果香搭配奶绿的味道。"],
  ]),
  ...tea("茶百道", "chabaidao", "FRUIT_TEA", [
    ["mango_pomelo", "yang-zhi-gan-lu-25361", "果香", "芒果甜香搭配柚子的酸甜，适合想喝果味时。", ["含蛋奶"]],
    ["passion_chrysanthemum", "tang-xin-ju-bai-xiang", "果香", "想让百香果的酸甜多一层花香，可以点这杯。"],
  ]),
  ...tea("古茗", "guming", "FRUIT_TEA", [
    ["cheese_grape", "chao-a-zhi-shi-pu-tao-gu-ming", "果香", "想喝有葡萄风味和芝士奶盖的一杯时可以选它。", ["含蛋奶"]],
    ["light_mango_pomelo", "yang-zhi-gan-lu-qing-ying-ban-25199", "果香", "想喝芒果柚子口味，可以从轻盈版开始。", ["含蛋奶"]],
    ["whole_orange", "yi-ke-xian-cheng", "果香", "这次选更明快的橙子风味。"],
  ]),
  ...tea("古茗", "guming", "MILK_TEA", [
    ["original_milk_tea", "gu-ming-nai-cha", "奶香", "想换到基础的红茶奶茶口味，先从这杯入手。"],
    ["uncle_milk_tea", "da-shu-nai-cha", "奶香", "有嚼感的奶茶适合想加点小料的时候。"],
    ["jasmine_milk", "mo-li-nai-lv-25227", "花香", "试试纯粹的茉莉茶香配奶。"],
    ["salty_yunnan_milk", "dian-hong-xian-lao-ru", "茶香", "想尝一点咸甜对比，可以点滇红咸酪乳。"],
  ]),
  ...tea("喜茶", "heytea", "FRUIT_TEA", [
    ["grape", "duo-rou-pu-tao-shou-chuang", "果香", "喝得到葡萄果肉，适合想换一杯果味茶时。"],
    ["red_grapefruit", "man-bei-hong-you-shou-chuang", "果香", "用带点微苦的红柚换掉偏甜的水果。"],
    ["mango_pomelo", "mang-mang-gan-lu-shou-chuang", "果香", "换一杯以芒果为主的果饮。", ["含蛋奶"]],
    ["mulberry", "ku-hei-mei-sang-shou-chuang", "果香", "试试桑葚莓果的酸甜口味。"],
  ]),
  ...tea("喜茶", "heytea", "PURE_TEA", [
    ["fresh_oolong", "xian-cui-shan-qing-wu-long", "茶香", "想单喝茶，可以试试鲜萃乌龙的清香。"],
    ["fresh_gardenia", "xian-cui-bai-lu-zhi-zi", "花香", "用清冽的栀子香替换普通纯茶。"],
    ["fresh_jasmine", "xian-cui-jiu-xun-mo-wang", "花香", "点一杯茉莉香更突出的纯茶。"],
  ]),
  ...tea("沪上阿姨", "auntea", "MILK_TEA", [
    ["glutinous_rice_milk", "xue-nuo-mi-nai-cha", "奶香", "糯米给奶茶加几口嚼感，适合想喝浓一点时。"],
    ["brown_sugar_pearls", "shou-zuo-hei-tang-bo-bo-niu-ru-cha", "奶香", "试试黑糖风味和波波的组合。"],
    ["red_bean_milk", "mian-mian-hong-dou-nai-cha", "奶香", "用绵软红豆换掉平时的珍珠小料。"],
    ["cake_milk", "fu-gu-dan-gao-nai-cha-hu-shang-a-yi", "奶香", "想喝偏甜点风味的奶茶时可以试试这杯。"],
  ]),
  ...tea("沪上阿姨", "auntea", "FRUIT_TEA", [
    ["peach_pomelo", "tao-tao-mi-you", "果香", "试试桃子的甜味和蜜柚的酸香。"],
    ["mango_pomelo", "yang-zhi-gan-lu-jing-dian-ban", "果香", "点一杯芒果风味扎实的经典杨枝甘露。", ["含蛋奶"]],
  ]),
  ...tea("霸王茶姬", "chagee", "MILK_TEA", [
    ["boya", "bo-ya-jue-xian", "花香", "想从招牌口味开始，先试茉莉鲜奶茶。"],
    ["glutinous_tea", "qing-qing-nuo-shan", "茶香", "想换点特别的茶香，可以试试青青糯山。"],
    ["peach_oolong", "hua-tian-wu-long", "果香", "试试白桃风味和乌龙奶茶搭在一起。"],
    ["roasted_oolong", "bai-wu-hong-chen", "茶香", "想喝浓一点的焙火风味，选白雾红尘。"],
    ["camellia", "xun-xiang-shan-cha", "花香", "想试花香鲜奶茶，可以从寻香山茶开始。"],
  ]),
  ...tea("霸王茶姬", "chagee", "FRUIT_TEA", [
    ["mango_pomelo", "jin-mang-yang-zhi-gan-lu", "果香", "常点鲜奶茶的话，这次换一杯芒果柚子口味。", ["含蛋奶"]],
  ]),
  ...tea("一点点", "yidiandian", "MILK_TEA", [
    ["boba", "bo-ba-nai-cha", "奶香", "想要更大颗的小料口感，可以点波霸奶茶。"],
    ["four_seasons_milk", "si-ji-nai-qing", "茶香", "想喝茶味轻柔的奶茶，试试四季奶青。"],
    ["ice_cream_black_tea", "bing-qi-lin-hong-cha-yi-dian-dian", "茶香", "冷饮里加一点冰淇淋，茶味和奶味会慢慢混在一起。"],
  ]),
  ...tea("一点点", "yidiandian", "FRUIT_TEA", [
    ["passion_mango", "bai-xiang-mang-mang-lv", "果香", "用百香果的酸香搭配芒果。"],
    ["hawthorn_green", "shan-zha-lv", "果香", "觉得单喝绿茶偏平淡时，可以选带山楂的风味。"],
  ]),
  ...tea("一点点", "yidiandian", "PURE_TEA", [
    ["tieguanyin", "qi-yun-guan-yin-yi-dian-dian", "茶香", "只想喝茶时，从观音茶底入手。"],
  ]),
  ...tea("奈雪的茶", "nayuki", "FRUIT_TEA", [
    ["mango_pomelo", "ba-qi-yang-zhi-gan-lu", "果香", "用芒果和柚子口味换掉日常奶茶。", ["含蛋奶"]],
    ["orange", "ba-qi-cheng-zi-25595", "果香", "适合想喝爽口橙子风味的时候。"],
  ]),
  ...tea("奈雪的茶", "nayuki", "MILK_TEA", [
    ["brulee_pearls", "kao-bu-lei-hei-tang-zhen-zhu", "奶香", "想尝焦糖风味，也想要珍珠的嚼感时选这一杯。"],
  ]),
  ...tea("书亦烧仙草", "shuyi", "MILK_TEA", [
    ["grass_jelly", "shu-yi-shao-xian-cao", "奶香", "想喝得到仙草和小料的奶茶，可以试试品牌招牌。"],
    ["black_oolong_milk", "hei-wu-long-xian-xiang-nai-cha", "茶香", "想让奶茶里的烘焙茶香更明显，可以换成黑乌龙。"],
    ["taro_brulee", "yu-ni-xiao-bu-lei", "奶香", "喜欢软糯口感的话，可以换成芋泥风味。"],
  ]),
  ...tea("书亦烧仙草", "shuyi", "FRUIT_TEA", [
    ["fruit_bucket", "yi-tong-shui-guo-cha", "果香", "想喝一杯水果风味更丰富的饮品时，可以点水果茶。"],
  ]),
  ...tea("茉莉奶白", "molinaibai", "FRUIT_TEA", [
    ["needle_grape", "zhen-wang-pu-tao", "果香", "想换一杯葡萄茶，可以试试针王葡萄。"],
  ]),
  ...tea("茉莉奶白", "molinaibai", "MILK_TEA", [
    ["jasmine_flower", "yi-duo-mo-li-hua", "花香", "从茉莉花香方向换个口味。"],
    ["orchid", "bai-lan", "花香", "在花香奶茶里换成白兰的风味。"],
    ["hojicha_soy", "bei-cha-yu-dou-ru", "豆香", "试试偏烘焙的焙茶与豆乳搭在一起。"],
  ]),
];

function meals(brand, prefix, sourceUrl, parser, menuLabel, entries) {
  return entries.map(([id, title, primaryTag, change, dietTags, extra]) => ({
    id: "chain_" + prefix + "_" + id,
    brand,
    title,
    category: "MEAL",
    primaryTag,
    change,
    dietTags,
    sourceUrl,
    parser,
    menuLabel,
    ...extra,
  }));
}

const restaurants = [
  ...meals("宜家餐厅", "ikea", ikeaMenu, "ikea", "宜家中国官方参考菜单 · 餐厅标价", [
    ["swedish_meatballs", "瑞典式肉丸", "咸香", "想吃肉丸，又想用土豆泥换掉米饭时可以试试。", ["含肉", "含蛋奶"]],
    ["salmon_vegetables", "香烤三文鱼配时蔬", "清鲜", "一份烤鱼配时蔬，想换淡一点的正餐可以选它。", ["含肉"]],
    ["steak_potatoes", "香烤牛排配V薯", "咸香", "用烤牛排和薯块换一顿西式主餐。", ["含肉"]],
    ["lamb_vegetables", "炙烤羊排配时蔬", "咸香", "想从牛肉换成羊肉时，可以选羊排配蔬菜。", ["含肉"]],
    ["pork_knuckle", "香烤猪肘配土豆泥和蔬菜", "咸香", "想吃份带土豆泥的烤肉主餐时选这道。", ["含肉", "含蛋奶"]],
    ["salmon_wellington", "惠灵顿三文鱼", "清鲜", "试试酥皮包裹鱼肉的口感。", ["含肉", "含麸质", "含蛋奶"]],
    ["beef_rice", "暖暖红烩牛肉饭", "酱香", "用带酱汁的红烩牛肉拌饭。", ["含肉"]],
    ["pork_rice", "经典卤肉饭", "酱香", "想点米饭主餐，可以选卤肉口味。", ["含肉"]],
    ["cod_potatoes", "鳕鱼V薯", "清鲜", "想换成鱼肉搭配薯块，可以点这道。", ["含肉", "含麸质"]],
    ["cheese_meat_pasta", "意式芝士肉酱面", "酱香", "想吃奶酪和肉酱，可以选意面。", ["含肉", "含麸质", "含蛋奶"]],
    ["plant_meatballs", "植物蛋白素肉丸", "咸香", "想尝植物蛋白做的丸子，可以选这份。", []],
    ["curry_plant_meatballs", "咖喱植物蛋白素肉丸", "酱香", "用咖喱丸子配饭，换一份不一样的主食。", []],
  ]),
  ...meals("魏家凉皮", "weijia", weijiaReport, "report", "2026-07-31 公开门店调价报道 · 上海门店有价格调整", [
    ["sesame_cold_noodles", "麻酱凉皮", "酱香", "想吃凉口主食时，可以点一份麻酱凉皮。", ["含麸质", "含坚果"], {
      pricePattern: "“麻酱凉皮”从\\d+元涨至(\\d+)元",
    }],
    ["rice_noodles", "三鲜米线", "清鲜", "想换一碗热汤米线，可以试试三鲜口味。", ["含肉"], {
      pricePattern: "“三鲜/麻辣米线”从\\d+元涨至(\\d+)元",
    }],
    ["spicy_rice_noodles", "麻辣米线", "香辣", "想吃热汤又想要辣味，可以点麻辣米线。", ["辣", "含肉"], {
      pricePattern: "“三鲜/麻辣米线”从\\d+元涨至(\\d+)元",
    }],
    ["angus_cheeseburger", "安格斯牛肉芝士堡", "咸香", "想换份汉堡，可以试试牛肉芝士的组合。", ["含肉", "含麸质", "含蛋奶"], {
      pricePattern: "“安格斯牛肉芝士堡”从\\d+元涨至(\\d+)元",
    }],
  ]),
];

export const sources = [...teas, ...restaurants];
