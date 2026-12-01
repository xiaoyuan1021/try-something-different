const teaBase = "https://www.nckfhsm.com/products/";
export const ikeaMenu = "https://www.ikea.cn/cn/zh/landing-page/1e0d9f6a97d045d5b669126f8c8969fd/";
export const teaMenuLabel = "中国大陆饮品资料库 · 默认规格 · 未指定门店";
export const ikeaMenuLabel = "宜家中国官方菜单 · 各商场供应和价格可能不同";
const weijiaReport = "https://www.jjckb.cn/20260731/7b64794b672846e8a52a5cc117febac7/c.html";
const laoxiangjiReport = "https://static.cdsb.com/micropub/Articles/202605/f56b9700877084d6cd89fa9c0556496a.html";
const weijiaMealsReport = "https://news.ifeng.com/c/8vIMRZ8YP1t";
const shakeShackMenu = "https://seeat.ai/zh/menus/cn/shake-shack";
const shakeShackPhoto = "https://storage.googleapis.com/seeat-webapp-production-images/website-menu-pages/source-pages/16f45574a94163b7c79829ed168c22cf30e544adc6a6f52156d5824522bcaaaa.jpg";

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
    menuLabel: teaMenuLabel,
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
  ...tea("CoCo都可", "coco", "MILK_TEA", [
    ["pearl_milk_tea", "zhen-zhu-nai-cha-33366", "奶香", "点一杯基础奶茶，搭配有嚼劲的珍珠。"],
    ["milk_tea_trio", "nai-cha-san-xiong-di-33364", "奶香", "想喝带多种小料的奶茶时可以试这杯。"],
    ["brown_sugar_boba", "hei-tang-zhen-zhu-nai-cha-coco-dou-ke", "奶香", "用黑糖珍珠给经典奶茶添一点焦糖香。"],
    ["salted_cheese_oolong", "xian-lao-ya-shi-xiang", "茶香", "试试鸭屎香乌龙搭配带咸味的奶盖。"],
  ]),
  ...tea("CoCo都可", "coco", "FRUIT_TEA", [
    ["passion_duo", "xian-bai-xiang-shuang-xiang-pao-33582", "果香", "用百香果的酸香换掉平时的奶味。"],
    ["passion_green", "bai-xiang-lv-cha-coco-dou-ke", "果香", "想喝一杯清爽的酸甜果茶，可以点百香绿茶。"],
    ["lemon_tea", "shou-da-ning-meng-cha-coco-dou-ke", "清爽", "想喝味道更直接的柠檬茶，可以试试手打版。"],
    ["guava_lemon", "ba-le-ning-meng-coco-dou-ke", "果香", "试试芭乐和柠檬混在一起的果香。"],
  ]),
  ...tea("乐乐茶", "leletea", "MILK_TEA", [
    ["brown_sugar_boba", "hei-tang-bo-ba-zang-zang-cha", "奶香", "试试黑糖波霸的焦香和嚼劲。"],
    ["matcha_boba", "xian-fa-lao-mo-cha-zang-zang-cha", "茶香", "想换掉红茶底时，可以试试抹茶搭配黑糖珍珠。"],
    ["taro_boba", "xian-fa-lao-yu-ni-bo-ba-xi-lan-hong-cha-xian-tian-jiao-xiang", "奶香", "用芋泥和波霸给锡兰红茶加一点软糯口感。"],
  ]),
  ...tea("乐乐茶", "leletea", "FRUIT_TEA", [
    ["mango_pomelo", "yang-zhi-gan-lu-bai-he-bu-ni", "果香", "想点芒果口味时可以试试杨枝甘露。", ["含蛋奶"]],
    ["grape_cheese", "pu-tao-lao-lao", "果香", "想喝葡萄味，也想留一点奶酪的醇厚感时选它。", ["含蛋奶"]],
    ["strawberry_peach_cheese", "cao-mei-tao-zi-lao-lao", "果香", "试试草莓和桃子的甜香搭配奶酪。", ["含蛋奶"]],
    ["hawthorn_strawberry", "ye-shan-zha-cao-mei-bing-suan-tian-qing-tou", "果香", "想多一点酸味，可以选山楂加草莓。"],
  ]),
  ...tea("7分甜", "sevenfen", "MILK_TEA", [
    ["caramel_biscuit", "jiao-tang-bing-gan-bo-bo-nai-cha", "奶香", "想喝偏甜点风味的奶茶，可以尝试焦糖饼干味。"],
    ["caramel_brulee", "jiao-tang-hou-bu-lei-bo-bo-nai-cha", "奶香", "试试焦糖布蕾风味搭配波波小料。"],
  ]),
  ...tea("7分甜", "sevenfen", "FRUIT_TEA", [
    ["mango_pomelo", "yang-zhi-gan-lu-jing-dian-ban-2", "果香", "喜欢芒果和柚子搭配时，可以点经典规格。", ["含蛋奶"]],
    ["strawberry_mango", "cao-mei-gu-ti-yang-zhi-gan-lu", "果香", "想在杨枝甘露风味上加一些草莓香，可以试这款。", ["含蛋奶"]],
    ["juicy_orange", "bao-zhi-xian-cheng-2", "果香", "这次试试橙子的酸甜滋味。"],
  ]),
  ...tea("柠檬向右", "lemonright", "FRUIT_TEA", [
    ["apple_lemon", "yi-ke-ping-guo-ning-meng-cha", "果香", "喜欢苹果香时，可以用它替换基础柠檬茶。"],
    ["oolong_lemon", "ya-shi-xiang-ning-meng-cha-6", "清爽", "想让柠檬茶多一点乌龙香，可以点鸭屎香茶底。"],
    ["dahongpao_lemon", "yan-yun-da-hong-pao-ning-meng-cha-ning-meng-xiang-you", "茶香", "试试焙火更明显的大红袍搭柠檬。"],
    ["grape_pomelo_lemon", "pu-tao-bai-you-ning-meng-cha", "果香", "柠檬之外再加葡萄和白柚，果味更丰富。"],
  ]),
  ...tea("柠檬向右", "lemonright", "MILK_TEA", [
    ["sesame_milk", "da-hong-pao-hei-zhi-ma-qing-ru-cha", "茶香", "想喝带黑芝麻香的轻乳茶，可以从这杯入手。"],
  ]),
  ...tea("爷爷不泡茶", "grandpa", "MILK_TEA", [
    ["rose_roasted_milk", "sai-wai-mei-gui-kao-nai", "花香", "想试试玫瑰搭烤奶的风味时，可以点这杯。"],
    ["matcha_brown_sugar", "mo-cha-hei-tang-zhen-zhu-ye-ye-bu-pao-cha", "茶香", "用抹茶替换常点的红茶底，保留黑糖珍珠。"],
    ["handmade_boba", "you-jue-tou-shou-ao-zhen-zhu", "奶香", "想要更明显的小料嚼感，可以试手熬珍珠。"],
    ["berry_milk", "qq-mei-mei-nai-cha-ye-ye-bu-pao-cha", "果香", "想点带莓果风味的奶茶时，可以试这一杯。"],
  ]),
  ...tea("益禾堂", "yihetang", "MILK_TEA", [
    ["roasted_milk", "yi-he-kao-nai", "奶香", "初次点这家，想尝带烘烤香的奶茶可以选它。"],
    ["pearl_milk_tea", "zhen-zhu-nai-cha", "奶香", "想喝经典奶茶并保留珍珠，可以从这款开始。"],
    ["thai_milk", "zhen-xuan-tai-nai-yi-he-tang", "茶香", "试试泰式奶茶的浓甜茶味。"],
  ]),
  ...tea("益禾堂", "yihetang", "FRUIT_TEA", [
    ["mango_pomelo", "yang-zhi-gan-lu-1", "果香", "想把奶茶换成芒果甜香主导的饮品，可以点它。", ["含蛋奶"]],
    ["jasmine_peach", "mi-tao-mo-li-bing-cha-yi-he-tang", "花香", "用蜜桃甜香搭茉莉茶，可以点一杯冰饮。"],
    ["strawberry_ice_tea", "hong-yan-cao-mei-bing-cha", "果香", "拿草莓果茶换掉偏甜的奶茶。"],
  ]),
  ...tea("KOI", "koi", "MILK_TEA", [
    ["roasted_oolong", "tan-wu-long-nai-cha", "茶香", "想喝焙火香更清楚的奶茶，可以试碳乌龙。"],
    ["earl_grey", "bo-jue-nai-cha", "茶香", "用伯爵红茶的香气换掉平时的奶茶茶底。"],
    ["boba", "bo-ba-nai-cha-1", "奶香", "想喝带大颗小料的奶茶时，可以点波霸。"],
    ["golden_boba", "huang-jin-zhen-nai", "奶香", "想尝这家的经典珍珠口感，可以试这杯。"],
  ]),
  ...tea("KOI", "koi", "FRUIT_TEA", [
    ["strawberry_tea", "san-chong-cao-mei-guo-cha", "果香", "喜欢草莓风味时，可以试果茶这个版本。"],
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
  ...meals("宜家餐厅", "ikea", ikeaMenu, "ikea", ikeaMenuLabel, [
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
    ["smoked_salmon", "热熏三文鱼", "清鲜", "换成烟熏风味的三文鱼，搭配喜欢的配菜。", ["含肉"]],
    ["salmon_wrap", "烟熏三文鱼卷", "清鲜", "想吃轻便一点的主食，可以选烟熏鱼卷。", ["含肉", "含麸质"]],
    ["beef_cheese_wrap", "牛肉芝士卷", "咸香", "用薄饼把牛肉和芝士卷起来，换掉米饭主食。", ["含肉", "含麸质", "含蛋奶"]],
    ["chicken_caesar", "鸡肉凯撒色拉", "清鲜", "想换成菜叶和鸡肉搭配的轻食时可以选它。", ["含肉"]],
    ["plant_burger", "植物基迷你汉堡", "咸香", "想试试小份植物基汉堡的人可以点它。", ["含麸质"]],
    ["falafel", "鹰嘴豆泥丸", "豆香", "想换一种豆类为主的搭配，可以试试鹰嘴豆泥丸。", []],
    ["chicken_leg", "香烤鸡腿", "咸香", "喜欢烤制鸡肉的口感，可以点鸡腿再搭配主食。", ["含肉"]],
    ["plant_chicken_pasta", "植物素鸡块意面儿童餐", "酱香", "想给孩子换一份意面，可以看看这份植物素鸡块搭配。", ["含麸质"]],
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
  ...meals("魏家凉皮", "weijia", weijiaMealsReport, "report", "2026-08 上海、西安等门店标价 · 公开报道", [
    ["signature_liangpi", "秘制凉皮", "酱香", "试试另一款凉皮调味，点餐时可以问需不需要辣。", ["含麸质"], {
      pricePattern: "秘制凉皮、粉皮从\\d+元涨至(\\d+)元",
    }],
    ["ribs_rice", "排骨米饭套餐", "咸香", "想点带荤菜的米饭套餐，可以选排骨。", ["含肉"], {
      pricePattern: "排骨米饭套餐、卤肉饭套餐从\\d+元涨至(\\d+)元",
    }],
    ["braised_pork_rice", "卤肉饭套餐", "酱香", "喜欢酱汁配米饭，可以试一下卤肉饭套餐。", ["含肉"], {
      pricePattern: "排骨米饭套餐、卤肉饭套餐从\\d+元涨至(\\d+)元",
    }],
  ]),
  ...meals("老乡鸡", "laoxiangji", laoxiangjiReport, "report", "2026-04-22 老乡鸡小程序外卖订单 · 受访门店示例", [
    ["chicken_soup_small", "金牌老母鸡汤小份", "清鲜", "点一份小碗鸡汤，可按需要单点配菜和米饭。", ["含肉"], {
      pricePattern: "金牌老母鸡汤小份的价格为\\d+元，22日为(\\d+)元",
    }],
    ["cabbage_tofu", "白菜炖豆腐", "豆香", "想加一道白菜配豆腐的热菜时，可以选这份。", [], {
      pricePattern: "白菜炖豆腐的价格为\\d+元，22日变成了(\\d+)元",
    }],
  ]),
  ...meals("Shake Shack", "shakeshack", shakeShackMenu, "menuSnapshot", "秦皇岛阿那亚门店 · 2026-10 上传菜单照片", [
    ["shackburger_single", "招牌牛肉堡（单层）", "咸香", "想换成一份带芝士和蔬菜的牛肉汉堡，可以从单层开始。", ["含肉", "含麸质", "含蛋奶"], {
      photoUrl: shakeShackPhoto,
      menuTitle: "招牌牛肉堡",
      offerName: "单层",
    }],
    ["shackburger_double", "招牌牛肉堡（双层）", "咸香", "想吃双层牛肉饼时，可以点这份招牌汉堡。", ["含肉", "含麸质", "含蛋奶"], {
      photoUrl: shakeShackPhoto,
      menuTitle: "招牌牛肉堡",
      offerName: "双层",
    }],
  ]),
];

export const sources = [...teas, ...restaurants];
