import { chabaidaoSheetMenu } from "./chabaidao-sheet-menu.mjs";
import { grandpaSheetSources } from "./grandpa-sheet-menu.mjs";
import { homestyleSheetMenu } from "./homestyle-sheet-menu.mjs";
import { mixueSheetMenu } from "./mixue-sheet-menu.mjs";
import { storeSheetMenu } from "./store-sheet-menu.mjs";

const teaBase = "https://www.nckfhsm.com/products/";
const tastienStudy = "https://lwtj.shzu.edu.cn/openfile?dbid=72&lwsing=acc865b7dbdfac4dd1a9f41e44860e96&objid=52_56_56_56_52";
const haidilaoStudy = "https://www.cmbi.com.hk/upload/202508/20250821106451.pdf";
const haidilaoStudyMirror = "https://hk-official.cmbi.info/upload/53551a1d-b46f-457d-8bf2-b50a558076fa.pdf";
const dominoLaunch = "https://news.sina.com.cn/sx/2026-03-16/detail-inhreeev8868863.shtml";
const dominoPizzaPoster = "https://k.sinaimg.cn/n/business/crawl/584/w550h834/20260317/de7e-e67561ad00c802ec07f9e526cecc9982.jpg/w700d1q75cms.jpg?by=cms_fixed_width";
const dominoMealsPoster = "https://k.sinaimg.cn/n/business/crawl/584/w550h834/20260317/8d1a-bda35574bbe6c947ef80474f7103f8d9.jpg/w700d1q75cms.jpg?by=cms_fixed_width";
export const retiredBrands = new Set(["宜家餐厅", "Shake Shack"]);

export const teaMenuLabel = "中国大陆饮品资料库 · 默认规格 · 未指定门店";
const weijiaReport = "https://www.jjckb.cn/20260731/7b64794b672846e8a52a5cc117febac7/c.html";
const laoxiangjiReport = "https://static.cdsb.com/micropub/Articles/202605/f56b9700877084d6cd89fa9c0556496a.html";
const laoxiangjiDinner = "https://feng.ifeng.com/c/8xA2hr7H9GR";
const laoxiangjiFoodHall = "https://caifuhao.eastmoney.com/news/20260122082059660219230";
const laoxiangjiReceipt = "https://linux.do/t/topic/3075653";
const laoxiangjiReceiptImage = "https://cdn3.ldstatic.com/original/4X/0/b/2/0b209bb99dfcfc950b4e1b59db29a8284e9e38bb.jpeg";
const laoxiangjiReceiptSha256 = "8c3a9186122f3dc0ce14f31669622efa5b1510b30d77e149ba217ebe3c51ab19";
const pizzaHutPizza = "https://res.4008123123.com/phhs_ios/Pizza.htm";
const pizzaHutMeals = "https://res.4008123123.com/phhs_ios/fan.htm";
const pizzaHutAutumn = "https://www.foodinc.com.cn/2026/09/30/20260930005/";
const pizzaHutLabel = "必胜客宅急送官方参考菜单 · 实际外送价随门店和地址变化";
const dicosPost = (id) => `https://www.sina.cn/news/detail/${id}.html`;
const dicosSpringReport = "https://www.36kr.com/p/3717146241808009";
const weijiaMealsReport = "https://news.ifeng.com/c/8vIMRZ8YP1t";
const jiangningNoodles = "https://hgc.njmu.edu.cn/_t1705/2024/0628/c2448a266829/page.htm";
const shaxianSampleMenu = "https://m.gzxdfpr.com/csxw/2755.html";
const shaxianChickenLeg = "https://www.zspx8.com/pro/234.html";
const shaxianJd = "https://dir.jd.com/guide/jd-geo-guide-sha-xian-xiao-chi-jing-dong-wai-mai-sha-xian-xiao-chi-zhi-v1";
const kfcShanghaiMenu = "https://drivethruindex.com/restaurants/cn/sh/%E4%B8%8A%E6%B5%B7/kfc-SH1391?lang=zh-hans";
const mcdBurgerMenu = "https://www.mcdonalds.com.cn/product/mcdonalds/hamburgers";
const mcdDipping = "https://www.mcdonalds.com.cn/news/20261130-Dipping/";
const mcdWings = "https://www.mcdonalds.com.cn/know_your_icon/McSpicy-Wings-Star-Product";
const weijiaMenu = "https://www.weijia1999.com/html/brand/264.html";
const laoxiangjiFreshDishes = "https://www.bjnews.com.cn/detail/1781071451129000.html";
const dominoHarbin = "https://app.xinhuanet.com/news/article.html?articleId=20260720302daa5d4e194e9db563b0098aeec14f";
const dominoMainDishes = "https://app.xinhuanet.com/news/article.html?articleId=5579d5a135d519a8eb78c4b25d6aac4e";
const historicalPriceSources = new Set([
  weijiaReport, weijiaMealsReport, laoxiangjiReport, laoxiangjiFoodHall, laoxiangjiReceipt, dicosSpringReport,
]);

function tea(brand, prefix, category, entries, recordServing = false) {
  return entries.map(([id, slug, primaryTag, change, dietTags, menuLabel]) => ({
    id: "chain_" + prefix + "_" + id,
    brand,
    category,
    primaryTag,
    change,
    dietTags: dietTags ?? (category === "MILK_TEA" ? ["含蛋奶"] : []),
    sourceUrl: teaBase + slug,
    parser: "tea",
    menuLabel: menuLabel ?? teaMenuLabel,
    ...(recordServing ? { recordServing } : {}),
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
    ["ruby_pomegranate_grape", "hong-yu-shi-liu-pu-tao", "果香", "想选果味更足的饮品，可以试试石榴和葡萄的搭配。"],
    ["apple_dahongpao", "ping-guo-da-hong-pao-gu-ming", "果香", "想同时喝到苹果的酸甜和大红袍的茶香，可以选这杯。"],
  ]),
  ...tea("古茗", "guming", "MILK_TEA", [
    ["original_milk_tea", "gu-ming-nai-cha", "奶香", "想换到基础的红茶奶茶口味，先从这杯入手。"],
    ["uncle_milk_tea", "da-shu-nai-cha", "奶香", "有嚼感的奶茶适合想加点小料的时候。"],
    ["jasmine_milk", "mo-li-nai-lv-25227", "花香", "试试纯粹的茉莉茶香配奶。"],
    ["salty_yunnan_milk", "dian-hong-xian-lao-ru", "茶香", "想尝一点咸甜对比，可以点滇红咸酪乳。"],
    ["strawberry_milk_mochi", "mei-mei-nai-ma-shu-gu-ming", "果香", "用草莓的酸甜搭配茉莉茶和软糯麻薯，喝前可以搅一搅。", ["含蛋奶"],
      "2026-11-29 草莓季上新 · 中杯 · 大陆饮品资料库参考价"],
    ["salted_cream_dahongpao", "xian-nai-you-da-hong-pao", "茶香", "喜欢焙火茶香，可以试试咸奶油配大红袍。"],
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

const expandedTeas = [
  ...tea("茶百道", "chabaidao", "FRUIT_TEA", [
    ["mang_mang_nai_lv_50589", "mang-mang-nai-lv-50589", "果香", "芒果风味搭配茉莉奶绿。", ["含蛋奶"]],
  ], true),
  ...tea("茶百道", "chabaidao", "MILK_TEA", [
    ["xiao_huang_you_wei_na_si", "xiao-huang-you-wei-na-si", "奶香", "想试黄油和乌龙茶的搭配，可以选维纳斯风味。"],
    ["xiao_huang_you_xi_lan", "xiao-huang-you-xi-lan", "奶香", "锡兰红茶配黄油与焦糖，奶香更突出。"],
    ["fu_de_liu_you", "fu-de-liu-you", "奶香", "用麻薯、黑糖珍珠和芋泥增加口感。", []],
  ], true),
  ...tea("蜜雪冰城", "mixue", "MILK_TEA", [
    ["xue_wang_xue_ding_mo_cha", "xue-wang-xue-ding-mo-cha", "奶香", "抹茶搭配冰淇淋，想喝有雪顶的可以试这杯。"],
  ], true),
  ...tea("蜜雪冰城", "mixue", "FRUIT_TEA", [
    ["you_gan_xiang_ning_cha", "you-gan-xiang-ning-cha", "果香", "试试油柑的回甘和香水柠檬的酸香。"],
    ["mei_gui_xiang_ning_cha", "mei-gui-xiang-ning-cha", "花香", "想让柠檬茶多一层玫瑰花香，可以选这款。"],
    ["tao_tao_san_hua_li", "tao-tao-san-hua-li", "果香", "用三华李的果味换掉常见的柠檬口味。"],
  ], true),
  ...tea("古茗", "guming", "MILK_TEA", [
    ["dian_hong_ti_la_mi_su", "dian-hong-ti-la-mi-su", "奶香", "滇红风味配芝士、奶油和黑糖珍珠。"],
    ["qian_li_mu_shan_hong", "qian-li-mu-shan-hong", "茶香", "想喝岩茶风味的奶茶，可以试大红袍与牛乳搭配的这款。"],
    ["hong_yan_tao_jiao_dun_nai", "hong-yan-tao-jiao-dun-nai", "奶香", "岩茶、桃胶和牛乳是这杯的主要搭配。"],
  ], true),
  ...tea("茉莉奶白", "molinaibai", "MILK_TEA", [
    ["li_zi_xiang_yu_xian_lao_ru", "li-zi-xiang-yu-xian-lao-ru", "奶香", "试试板栗、香芋与咸酪乳的组合。"],
    ["bei_cha_fen_guo_cui_mai_mai", "bei-cha-fen-guo-cui-mai-mai", "茶香", "想换成焙茶风味并尝一点软糯配料时可以选它。"],
  ], true),
  ...tea("茉莉奶白", "molinaibai", "FRUIT_TEA", [
    ["bu_chi_ku_zhen_wang_ku_gua_guo_shu_cha", "bu-chi-ku-zhen-wang-ku-gua-guo-shu-cha", "果香", "青提、苦瓜和黄柠檬搭配茉莉绿茶。"],
  ], true),
  ...tea("喜茶", "heytea", "MILK_TEA", [
    ["shou_da_mi_nuo_nuo_niu_ru_cha", "shou-da-mi-nuo-nuo-niu-ru-cha", "奶香", "想喝有软糯口感的牛乳茶，可以选这杯。"],
    ["dan_hong_chuan_tong_ru_cha", "dan-hong-chuan-tong-ru-cha", "茶香", "想喝偏红茶和焦糖风味的乳茶时可以选它。"],
    ["re_mu_chun_huang_cha_shou_zhu_ru_cha", "re-mu-chun-huang-cha-shou-zhu-ru-cha", "茶香", "这款热乳茶以黄茶和炒米为风味。"],
    ["re_juan_shan_hua_xian_mo_li", "re-juan-shan-hua-xian-mo-li", "花香", "想喝热奶茶又喜欢茉莉和玫瑰香时可以试它。"],
  ], true),
  ...tea("霸王茶姬", "chagee", "MILK_TEA", [
    ["tai_nai_yun_duo_guo_guo", "tai-nai-yun-duo-guo-guo", "奶香", "想尝泰式红茶风味与芝士的组合，可以选这杯。"],
    ["cheng_qiao_ke_ke", "cheng-qiao-ke-ke", "奶香", "想试橙香和可可的组合，可以选这杯红茶饮。"],
  ], true),
  ...tea("霸王茶姬", "chagee", "PURE_TEA", [
    ["wan_shan_hong_wu", "wan-shan-hong-wu", "茶香", "想喝偏乌龙茶香，可以看这款铁观音风味。"],
  ], true),
  ...tea("沪上阿姨", "auntea", "FRUIT_TEA", [
    ["bo_luo_wan_shan_zhu", "bo-luo-wan-shan-zhu", "果香", "想换一种热带水果搭配，可以看看菠萝和山竹。"],
    ["bao_duo_rou_che_li_mei_mei", "bao-duo-rou-che-li-mei-mei", "果香", "把车厘子、莓果和茉莉绿茶搭在一杯。"],
    ["wen_chao_die_cao_mei_da_fu", "wen-chao-die-cao-mei-da-fu", "果香", "喜欢草莓、米麻薯和奶冻时，可以看看温饮款。", ["含蛋奶"]],
  ], true),
  ...tea("沪上阿姨", "auntea", "MILK_TEA", [
    ["yi_mo_xiang_si_hong_dou_mo_cha", "yi-mo-xiang-si-hong-dou-mo-cha", "茶香", "想要抹茶配红豆的风味，可以看看这款。", []],
    ["tang_kao_ban_li_xi_lan_nai_cha", "tang-kao-ban-li-xi-lan-nai-cha", "奶香", "想喝有烤栗香的锡兰奶茶，可以选这杯。"],
  ], true),
  ...tea("一点点", "yidiandian", "FRUIT_TEA", [
    ["yang_le_duo_lv", "yang-le-duo-lv", "清爽", "用养乐多的酸甜搭配茉莉绿茶。", ["含蛋奶"]],
    ["gan_zhe_ma_ti_qing", "gan-zhe-ma-ti-qing", "清爽", "想喝带马蹄口感的乌龙茶，可以试这款。"],
  ], true),
  ...tea("一点点", "yidiandian", "MILK_TEA", [
    ["hu_po_tai_fei_nai_cha", "hu-po-tai-fei-nai-cha", "奶香", "想喝太妃糖风味的奶茶，可以看看这杯。"],
    ["guan_yin_ning_meng_nai_cha", "guan-yin-ning-meng-nai-cha", "果香", "用香水柠檬和乌龙茶搭出不同的奶茶风味。"],
  ], true),
  ...tea("一点点", "yidiandian", "PURE_TEA", [
    ["gui_hua_qi_yun_guan_yin", "gui-hua-qi-yun-guan-yin", "花香", "喜欢桂花香时，可以用它搭配铁观音。"],
  ], true),
  ...tea("奈雪的茶", "nayuki", "FRUIT_TEA", [
    ["chu_xue_yun_lao_lan_mei", "chu-xue-yun-lao-lan-mei", "果香", "想喝莓果配芝士奶盖时，可以看蓝莓版。", ["含蛋奶"]],
    ["chu_xue_yun_lao_ba_le", "chu-xue-yun-lao-ba-le", "果香", "芭乐、茉莉和芝士奶盖是这杯的搭配。", ["含蛋奶"]],
    ["chu_xue_yun_lao_ping_guo", "chu-xue-yun-lao-ping-guo", "果香", "想要苹果汁带来的酸甜，可以选这里的苹果版。", ["含蛋奶"]],
    ["chu_xue_yun_lao_pu_tao", "chu-xue-yun-lao-pu-tao", "果香", "喜欢葡萄茶和芝士奶盖时，可以试这杯。", ["含蛋奶"]],
  ], true),
  ...tea("乐乐茶", "leletea", "MILK_TEA", [
    ["xi_lan_mu_shu_sui_sui_bing_huang_xin_mu_shu", "xi-lan-mu-shu-sui-sui-bing-huang-xin-mu-shu", "奶香", "想喝有黄心木薯配料的锡兰冰饮，可以试这款。"],
    ["jiao_tang_nuo_ban_li_shuang_chong_jiao_tang_ban_li_xiang", "jiao-tang-nuo-ban-li-shuang-chong-jiao-tang-ban-li-xiang", "奶香", "用板栗、焦糖和麻薯给红茶底增加口感。"],
  ], true),
  ...tea("乐乐茶", "leletea", "FRUIT_TEA", [
    ["cao_mei_ma_shu_sheng_da_ye_ren_qi_hui_gui", "cao-mei-ma-shu-sheng-da-ye-ren-qi-hui-gui", "果香", "用草莓、椰乳和麻薯搭一杯。"],
    ["sheng_nai_lao_tian_cao_mei_xue_bing_qing_ying_ma_si_ka_peng", "sheng-nai-lao-tian-cao-mei-xue-bing-qing-ying-ma-si-ka-peng", "果香", "想喝草莓配马斯卡彭奶酪，可以选这杯雪冰。", ["含蛋奶"]],
  ], true),
  ...tea("CoCo都可", "coco", "MILK_TEA", [
    ["xian_lao_chun_cha", "xian-lao-chun-cha", "奶香", "想用一层咸酪配茶底，可以看看这杯。"],
    ["xue_yu_xian_lao_qing_ke_nai_cha", "xue-yu-xian-lao-qing-ke-nai-cha", "奶香", "大红袍、青稞和咸酪奶盖做成的奶茶。"],
    ["xue_yu_xian_lao_qing_ke_niu_ru_cha", "xue-yu-xian-lao-qing-ke-niu-ru-cha", "奶香", "想喝加牛乳的咸酪青稞款，可以选这一版。"],
  ], true),
  ...tea("CoCo都可", "coco", "FRUIT_TEA", [
    ["ba_le_bing_sha_coco_dou_ke", "ba-le-bing-sha-coco-dou-ke", "果香", "用芭乐和茉莉绿茶换一种冰沙果味。"],
  ], true),
  ...tea("书亦烧仙草", "shuyi", "MILK_TEA", [
    ["hei_wu_long_ma_shu", "hei-wu-long-ma-shu", "茶香", "想喝牛乳乌龙茶并加米麻薯，可以选这一杯。"],
    ["yi_tong_yan_mai_nai_shao_xian_cao", "yi-tong-yan-mai-nai-shao-xian-cao", "奶香", "适合想试仙草、珍珠、红豆多种配料的一杯。", ["含蛋奶", "含坚果"]],
    ["mo_bai", "mo-bai", "花香", "牛乳配茉莉绿茶，可以尝一尝花香明显的口味。"],
    ["you_lan_shu_yi_shao_xian_cao", "you-lan-shu-yi-shao-xian-cao", "茶香", "喜欢铁观音底的牛乳茶，可以试幽兰。"],
    ["zhi_xia_shu_yi_shao_xian_cao", "zhi-xia-shu-yi-shao-xian-cao", "花香", "想换一杯栀子花风味的牛乳茶，可以看看栀夏。"],
  ], true),
  ...tea("爷爷不泡茶", "grandpa", "FRUIT_TEA", [
    ["hai_yan_ning_meng_nai", "hai-yan-ning-meng-nai", "果香", "想试柠檬、海盐和芝士奶盖的搭配，可以看看这款。", ["含蛋奶"]],
    ["xing_yun_xiao_hong_shi", "xing-yun-xiao-hong-shi", "果香", "红柿、黄杏、桂花和碧螺春是这杯的搭配。"],
  ], true),
  ...tea("爷爷不泡茶", "grandpa", "MILK_TEA", [
    ["chong_ban_mei_gui", "chong-ban-mei-gui", "花香", "选这杯可以尝到玫瑰与茉莉绿茶的花香。"],
    ["wu_han_mo_li", "wu-han-mo-li", "花香", "想喝茉莉茶底和牛乳的组合时，可以选这一杯。"],
    ["mo_cha_bai_lan_xiao_wan_zi", "mo-cha-bai-lan-xiao-wan-zi", "茶香", "想尝一点抹茶味和小丸子的口感，可以看看它。"],
  ], true),
  ...tea("柠檬向右", "lemonright", "FRUIT_TEA", [
    ["xin_xiang_shi_cheng_ning_meng_cha", "xin-xiang-shi-cheng-ning-meng-cha", "果香", "柠檬、橙子和苹果风味搭在一杯。"],
  ], true),
  ...tea("柠檬向右", "lemonright", "MILK_TEA", [
    ["zhi_li_hong_pu_tao_nai_cha", "zhi-li-hong-pu-tao-nai-cha", "果香", "想尝红葡萄和奶香的搭配，可以选这杯。"],
    ["xin_xiang_shi_cheng_qing_ru_cha", "xin-xiang-shi-cheng-qing-ru-cha", "果香", "想在橙子果味中加一点牛乳时，可以试轻乳茶款。"],
    ["hei_yao_qi_shi_bo_bo_nai_cha", "hei-yao-qi-shi-bo-bo-nai-cha", "奶香", "想喝黑糖珍珠和牛乳的搭配时，可以选它。"],
  ], true),
  ...tea("KOI", "koi", "MILK_TEA", [
    ["shui_jing_fen_jiao_cao_mei_nai_lv", "shui-jing-fen-jiao-cao-mei-nai-lv", "果香", "草莓、茉莉奶绿和水晶粉角搭配。"],
    ["gui_mi_ru_lao_jin_wu_long_nai_cha", "gui-mi-ru-lao-jin-wu-long-nai-cha", "花香", "桂花蜂蜜配金乌龙和乳酪，可以尝一尝。"],
    ["gui_mi_ru_lao_tan_wu_long_nai_cha", "gui-mi-ru-lao-tan-wu-long-nai-cha", "花香", "想用碳乌龙换掉金乌龙时，可以对比这个规格。"],
    ["fen_jiao_gui_mi_tan_wu_long_nai_cha", "fen-jiao-gui-mi-tan-wu-long-nai-cha", "花香", "想用粉角配桂蜜和碳乌龙，可以看看这杯。"],
  ], true),
  ...tea("KOI", "koi", "FRUIT_TEA", [
    ["san_chong_cao_mei_qing_guan_yin", "san-chong-cao-mei-qing-guan-yin", "果香", "想喝草莓口味又不点奶茶时，可以看青观音款。"],
  ], true),
  ...tea("7分甜", "sevenfen", "FRUIT_TEA", [
    ["bao_zhi_da_ju_7_fen_tian", "bao-zhi-da-ju-7-fen-tian", "果香", "用橙子、香柚和绿茶搭一杯。"],
    ["xiang_cao_nai_you_ju_zi", "xiang-cao-nai-you-ju-zi", "果香", "喜欢柑橘加奶油和香草籽的口味时，可以看这款。", ["含蛋奶"]],
    ["duo_mei_you_you_nai_fu", "duo-mei-you-you-nai-fu", "果香", "想喝草莓、蓝莓和柚子搭配的饮品，可以选它。", ["含蛋奶"]],
    ["ning_lao_ning_meng_bing_nai", "ning-lao-ning-meng-bing-nai", "果香", "用香水柠檬和冰牛乳换一种柠檬饮口感。", ["含蛋奶"]],
  ], true),
  ...tea("7分甜", "sevenfen", "MILK_TEA", [
    ["duo_mei_xiang_cao_zi", "duo-mei-xiang-cao-zi", "果香", "想尝草莓、香草籽和牛乳时，可以选这款。"],
  ], true),
  ...tea("益禾堂", "yihetang", "FRUIT_TEA", [
    ["pu_tao_xiao_wan_zi_yi_he_tang", "pu-tao-xiao-wan-zi-yi-he-tang", "果香", "葡萄风味和小丸子是一杯里两种口感。"],
    ["tai_nai_yang_zhi_gan_lu", "tai-nai-yang-zhi-gan-lu", "果香", "想把芒果、西米与泰式红茶搭配起来，可以看看这款。"],
  ], true),
  ...tea("益禾堂", "yihetang", "MILK_TEA", [
    ["mo_xiang_xian_mi_ru", "mo-xiang-xian-mi-ru", "花香", "牛乳、茉莉茶底和米麻薯的搭配。"],
  ], true),
  ...tea("益禾堂", "yihetang", "PURE_TEA", [
    ["cui_feng_mo_li_ba_wang_tong", "cui-feng-mo-li-ba-wang-tong", "花香", "想选大杯的茉莉绿茶，可以看看桶装。"],
    ["ri_zhao_hong_cha_ba_wang_tong", "ri-zhao-hong-cha-ba-wang-tong", "茶香", "想把桶装绿茶换成红茶，可以对比这一杯。"],
  ], true),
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
    ...(historicalPriceSources.has(sourceUrl) ? { priceHistorical: true } : {}),
    ...extra,
  }));
}

// Archived menus and posters can be rechecked byte for byte without substituting new prices.
function historicalMeals(brand, prefix, sourceUrl, menuLabel, evidenceUrl, evidenceSha256, evidenceMime, entries) {
  return meals(brand, prefix, sourceUrl, "pinnedPrice", menuLabel,
    entries.map(([slug, title, tag, change, dietTags, evidencePrice]) => [
      slug, title, tag, change, dietTags,
      { evidenceUrl, evidenceSha256, evidenceMime, evidencePrice, priceHistorical: true },
    ]),
  );
}

const restaurants = [
  ...meals("麦当劳", "mcd", mcdBurgerMenu, "listed", "麦当劳中国官方汉堡单品页 · 门店现价待查", [
    ["filet_o_fish", "麦香鱼", "清鲜", "想把牛肉或鸡肉换成鱼肉，可以看这款。", ["含肉", "含麸质"]],
    ["grilled_chicken_burger", "板烧鸡腿堡", "酱香", "想换成板烧鸡腿肉，可以看看这份单品。", ["含肉", "含麸质"]],
    ["mcchicken", "麦香鸡", "咸香", "想吃炸鸡肉汉堡时，可以选麦香鸡。", ["含肉", "含麸质"]],
    ["double_beef_and_sausage", "不素之霸双层牛堡", "咸香", "想选双层牛肉堡时，可以看这份单品。", ["含肉", "含麸质"]],
    ["single_cheeseburger", "吉士汉堡包", "奶香", "想点单层牛肉和芝士时，可以看看这款。", ["含肉", "含麸质", "含蛋奶"]],
  ]),
  ...meals("麦当劳", "mcd", mcdWings, "listed", "麦当劳中国官方单品介绍 · 份量及门店现价待查", [
    ["mcspicy_wings", "麦辣鸡翅", "香辣", "想给主餐加带辣味的鸡翅，可以看这道。", ["含肉", "辣", "含麸质"]],
  ]),
  ...meals("麦当劳", "mcd", mcdDipping, "listed", "2026-11-30 麦当劳中国新品发布 · 份量及门店现价待查", [
    ["dipping_chicken_strips", "蘸蘸脆鸡柳", "咸香", "想加一份适合蘸酱的鸡肉小食时，可以看这道。", ["含肉", "含麸质"]],
    ["spicy_chicken_strips", "麦辣脆鸡柳", "香辣", "想给鸡肉小食加一点辣味时，可以看麦辣款。", ["含肉", "含麸质", "辣"]],
  ]),
  ...meals("魏家凉皮", "weijia", weijiaMenu, "listed", "魏家餐饮官方魏家凉皮菜单 · 单份门店现价待查", [
    ["eight_treasure_porridge", "八宝粥", "清淡", "想配一碗杂粮粥时，可以点八宝粥。", []],
    ["preserved_egg_pork_congee", "皮蛋瘦肉粥", "咸香", "想吃咸口粥，可以点皮蛋配瘦肉。", ["含肉", "含蛋奶"]],
    ["roujiamo", "肉夹馍", "咸香", "想用一份馍夹肉替代米饭主食时，可以看看它。", ["含肉", "含麸质"]],
    ["pumpkin_porridge", "南瓜粥", "清淡", "想给凉皮或肉夹馍搭配热粥时，可以选南瓜口味。", []],
  ]),
  ...meals("老乡鸡", "laoxiangji", laoxiangjiFreshDishes, "listed", "2026-06-10 新京报报道老乡鸡门店现做菜品 · 单份现价待查", [
    ["farmhouse_pork_stir_fry", "农家小炒肉", "咸香", "想加一份小炒肉配饭时，可以看看这道菜。", ["含肉"]],
    ["preserved_mustard_pork", "梅菜扣肉", "酱香", "想把下饭菜换成梅干菜和扣肉时，可以试这道。", ["含肉"]],
  ]),
  ...meals("德克士", "dicos", "https://www.sina.cn/media/2245171881", "listed", "2026-11-30 品牌官方夜肆新品发布 · 夜间供应，单份售价待查", [
    ["night_spicy_chicken_bites", "夜肆热辣馋嘴鸡贝贝", "香辣", "想给夜宵配一份香辣鸡肉小食时，可以看看这款。", ["含肉", "辣"]],
    ["night_cumin_chicken_skewers", "夜肆孜然爆汁鸡肉串", "孜然", "想换成孜然口味的鸡肉小食，可以看每份三串的新品。", ["含肉"]],
  ]),
  ...meals("德克士", "dicos", dicosPost("5370892411733490"), "listed", "2026-11-30 品牌官方新品发布 · 单堡售价待查", [
    ["cheesy_angus_beef_burger", "芝士安格斯现煎厚牛堡", "奶香", "想吃煎牛肉加双重芝士的汉堡，可以选安格斯这款。", ["含肉", "含蛋奶", "含麸质"]],
  ]),
  ...meals("德克士", "dicos", dicosPost("5357121672581957"), "listed", "2026-10 品牌官方发布 · 单份售价及门店供应待查", [
    ["spicy_cheese_chicken_rice_burger", "辣芝士煎鸡黄金米汉堡", "香辣", "想把汉堡胚换成米饼，可以试辣芝士配煎鸡腿。", ["含肉", "含蛋奶", "辣"]],
  ]),
  ...meals("达美乐", "dominos", dominoHarbin, "listed", "2026-07 哈尔滨哈西万达开店菜单 · 规格及单份现价待查", [
    ["salted_egg_chicken_pizza", "金沙咸蛋黄嫩鸡比萨", "咸香", "想吃带一点咸蛋黄风味的鸡肉比萨，可以看这款。", ["含肉", "含蛋奶", "含麸质"]],
    ["wagyu_mushroom_pizza", "和牛芝香菌菇比萨", "奶香", "想换成牛肉、芝士和菌菇搭配，可以选它。", ["含肉", "含麸质", "含蛋奶"]],
  ]),
  ...meals("达美乐", "dominos", dominoMainDishes, "listed", "2026-03 达美乐中国主食菜单发布 · 单份门店现价待查", [
    ["porcini_bacon_pasta", "法式牛肝菌白汁培根意面", "奶香", "想吃白汁意面时，可以试培根和牛肝菌的组合。", ["含肉", "含麸质"]],
    ["italian_bolognese_pasta", "意大利风情肉酱面", "酱香", "想把比萨换成肉酱意面时，可以试这款。", ["含肉", "含麸质"]],
    ["curry_brisket_baked_rice", "咖喱牛腩焗饭", "酱香", "喜欢咖喱牛腩拌米饭时，可以看这份焗饭。", ["含肉"]],
    ["teriyaki_chicken_egg_rice", "日式照烧鸡腿肉蛋炒饭", "咸香", "想吃鸡腿肉、鸡蛋和照烧风味的饭时，可以选它。", ["含肉", "含蛋奶"]],
  ]),
  ...meals("兰州拉面", "lanzhou", jiangningNoodles, "report",
    "2024-07 南京医科大学江宁校区民族餐厅 · 同类窗口历史单份样本；街边门店售价待查", [
      ["sliced_beef_knife_noodles", "干切牛肉刀削面", "刀削面", "想换掉细拉面，可以试厚一些的刀削面搭配牛肉片。", ["含肉", "含麸质"],
        { sourceDish: "干切牛肉刀削" }],
      ["pickled_beef_knife_noodles", "酸菜牛肉刀削面", "酸香", "用酸菜的咸酸味搭配牛肉刀削面。", ["含肉", "含麸质"],
        { sourceDish: "酸菜牛肉刀削" }],
      ["braised_beef_knife_noodles", "红烧牛肉刀削面", "酱香", "想吃酱香重一点的汤面，可以选红烧牛肉刀削。", ["含肉", "含麸质"],
        { sourceDish: "红烧牛肉刀削" }],
      ["beef_fried_knife_noodles", "牛肉炒刀削面", "炒刀削面", "想吃干炒面，可以选牛肉和刀削面一起炒。", ["含肉", "含麸质"]],
      ["egg_fried_knife_noodles", "鸡蛋炒刀削面", "炒刀削面", "用炒鸡蛋搭配厚面条，想换掉牛肉浇头时可以看这款。", ["含蛋奶", "含麸质"]],
      ["chicken_fried_knife_noodles", "鸡肉炒刀削面", "炒刀削面", "想要一份干炒刀削时，可以把牛肉换成鸡肉。", ["含肉", "含麸质"]],
      ["egg_knife_noodles", "鸡蛋刀削面", "刀削面", "想吃带鸡蛋的刀削面时，可以先确认浇头和汤底。", ["含蛋奶", "含麸质"],
        { sourceDish: "鸡蛋刀削" }],
      ["beef_fried_pulled_noodles", "牛肉炒拉面", "炒面", "用牛肉干炒拉面换掉清汤牛肉面。", ["含肉", "含麸质"]],
      ["egg_fried_pulled_noodles", "鸡蛋炒拉面", "炒面", "想尝鸡蛋和拉面的组合，可以换成干炒。", ["含蛋奶", "含麸质"]],
      ["chicken_fried_pulled_noodles", "鸡肉炒拉面", "炒面", "想换一种干炒面，可以试试鸡肉口味的炒拉面。", ["含肉", "含麸质"]],
      ["tomato_egg_fried_noodles", "西红柿鸡蛋炒面", "酸香", "用番茄和鸡蛋给炒面加一点酸甜。", ["含蛋奶", "含麸质"]],
      ["braised_beef_fried_noodles", "红烧牛肉炒面", "酱香", "既想吃干炒面又喜欢红烧牛肉，可以选这款。", ["含肉", "含麸质"]],
    ].map(([id, title, tag, change, dietTags, extra = {}]) => [
      id, title, tag, change, dietTags, {
        pageMarker: "兰州拉面、刀削面系列",
        pricePattern: (extra.sourceDish ?? title) + "\\s+(\\d+(?:\\.\\d{1,2})?)\\s",
        priceHistorical: true,
      },
    ])),
  ...meals("沙县小吃", "shaxian", shaxianSampleMenu, "listed", "2022-04 赣州烹饪学校公开菜名示例 · 分店供应及现价待查", [
    ["fried_noodles", "炒面", "炒面", "想吃干炒的面条，可以先确认这家门店的配菜。", ["含麸质"]],
    ["egg_fried_rice", "蛋炒饭", "炒饭", "想吃简简单单的一碗饭，可以点鸡蛋炒饭。", ["含蛋奶"]],
    ["fried_rice_noodles", "炒细米粉", "炒粉", "想把面条换成细米粉，可以看看门店的炒粉。", []],
    ["fried_flat_rice_noodles", "炒河粉", "炒粉", "想换宽一些的米粉，可以点炒河粉。", []],
    ["egg_fried_noodles", "蛋炒面", "炒面", "保留炒面的吃法，加鸡蛋换一种口感。", ["含蛋奶", "含麸质"]],
    ["sausage_fried_rice", "香肠炒饭", "炒饭", "想要带点香肠咸香的炒饭，可以选这道。", ["含肉"]],
    ["beef_fried_rice", "牛肉炒饭", "炒饭", "想让炒饭里多一份牛肉，先确认门店有供应。", ["含肉"]],
    ["beef_fried_noodles", "牛肉炒面", "炒面", "想吃牛肉配干炒面，可以看看这一道。", ["含肉", "含麸质"]],
    ["braised_pork_rice", "卤肉饭", "卤味盖饭", "想用卤肉和卤汁拌米饭，可以看看店里的配菜。", ["含肉"]],
    ["pork_cutlet_rice", "大排饭", "盖饭", "想吃一块大排配饭，可以看看这家的大小和配菜。", ["含肉"]],
    ["duck_leg_rice", "鸭腿饭", "卤味盖饭", "想把鸡腿换成鸭腿时，可以看一下店里的鸭腿饭。", ["含肉"]],
  ]),
  ...meals("沙县小吃", "shaxian", shaxianChickenLeg, "listed", "沙县小吃加盟方产品页 · 鸡腿饭单份 · 门店现价待查", [
    ["chicken_leg_rice", "鸡腿饭", "鸡腿盖饭", "想吃鸡腿配米饭时，可以先看看所选门店附哪些配菜。", ["含肉"]],
  ]),
  ...meals("沙县小吃", "shaxian", shaxianJd, "report", "2026-10 杭州沙小龙·沙县浙大森林店 · 京东外卖历史常规单份价", [
    ["low_fat_chicken_leg_rice", "低脂鸡腿饭（沙小龙门店样本）", "鸡腿盖饭", "想点鸡腿配饭时，这一份是沙小龙示例门店的线上品项。", ["含肉"], {
      pageMarker: "沙小龙·沙县（浙大森林店）",
      pricePattern: "沙小龙·沙县（浙大森林店）\\s*——\\s*低脂鸡腿饭\\s*常规\\s*(\\d+(?:\\.\\d{1,2})?)元",
      priceHistorical: true,
    }],
  ]),
  ...meals("肯德基", "kfc", kfcShanghaiMenu, "storeMenu", "上海浦东郭守敬路498号门店 · 肯德基 App 自取标价快照", [
    ["orleans_chicken_burger", "新奥尔良烤鸡腿堡", "酱香", "想换烤鸡腿肉，可以看新奥尔良风味的汉堡。", ["含肉", "含麸质"]],
    ["crispy_chicken_burger", "劲脆鸡腿堡", "咸香", "想吃脆皮炸鸡腿堡时，可以看看劲脆口味。", ["含肉", "含麸质"]],
    ["double_tender_beef_burger", "汁汁双层嫩牛堡美式", "咸香", "想用双层牛肉换掉鸡腿堡，可以比较这份单品价。", ["含肉", "含麸质"]],
    ["golden_nuggets_five", "黄金鸡块（5块）", "咸香", "想给主餐加几块鸡块，可以选这一份五块装。", ["含肉", "含麸质"], "黄金鸡块(5块)"],
    ["hot_wings_two", "香辣鸡翅（2块）", "香辣", "想吃带辣味的炸翅，可以选这份两块装。", ["辣", "含肉", "含麸质"], "二块香辣鸡翅"],
    ["orleans_wings", "新奥尔良烤翅", "酱香", "不想吃裹粉炸翅时，可以看看烤翅。", ["含肉"]],
    ["popcorn_chicken", "劲爆鸡米花", "咸香", "想加一份方便分着吃的小食，可以试鸡米花。", ["含肉", "含麸质"]],
    ["red_bean_pie", "红豆派", "甜香", "想给正餐加一份豆沙甜点，可以选红豆派。", ["含麸质"]],
    ["lemon_black_tea", "柠檬红茶", "果香", "想用柠檬酸香解腻，可以选红茶底的这杯。", ["含咖啡因"], "柠檬红茶", "FRUIT_TEA"],
    ["brown_sugar_boba_milk_tea", "黑糖珍珠轻乳茶（冷热可选）", "奶香", "想喝有珍珠的茶饮，可以先挑冷饮或热饮。", ["含蛋奶"],
      "黑糖珍珠轻乳茶(冷热可选)", "MILK_TEA"],
  ].map(([id, title, tag, change, dietTags, sourceDish = title, category = "MEAL"]) => [
    id, title, tag, change, dietTags, { category, sourceDish, pageMarker: "郭守敬路498号6幢一层" },
  ])),
  ...meals("必胜客", "pizzahut", pizzaHutPizza, "pizzaHut", pizzaHutLabel, [
    ["curry_seafood_regular", "主厨葡式咖喱海鲜比萨", "清鲜", "想把咖喱鸡肉换成海鲜口味，可以试这一款。", ["含肉", "含麸质"], { productId: "223442", serving: "普装" }],
    ["cream_spinach_chicken_regular", "奶油菠菜鸡肉比萨", "奶香", "想用奶油和菠菜配鸡肉，可以看看这款。", ["含肉", "含麸质", "含蛋奶"], { productId: "223454", serving: "普装" }],
    ["cream_spinach_beef_regular", "奶油菠菜菲力牛肉比萨", "奶香", "想把奶油菠菜比萨上的鸡肉换成牛肉，可以点菲力款。", ["含肉", "含麸质", "含蛋奶"], { productId: "223448", serving: "普装" }],
    ["roasted_beef_regular", "炙烤牛肉比萨", "咸香", "想吃以炙烤牛肉为主的普装比萨，可以选这一款。", ["含肉", "含麸质"], { productId: "203943", serving: "普装" }],
    ["spicy_seafood_regular", "鲜香麻辣海鲜比萨", "香辣", "想给海鲜比萨换个麻辣味时，可以选这款。", ["含肉", "含麸质", "辣"], { productId: "223445", serving: "普装" }],
    ["supreme_small", "超级至尊比萨", "咸香", "一个人想吃比萨时，可以从小装开始。", ["含肉", "含麸质", "含蛋奶"], { productId: "23719", serving: "小装" }],
    ["supreme_regular", "超级至尊比萨", "咸香", "想和朋友分享香肠、牛肉和蔬菜口味，可以点普装。", ["含肉", "含麸质", "含蛋奶"], { productId: "23713", serving: "普装" }],
    ["supreme_large", "超级至尊比萨", "咸香", "多人一起吃时，可以看一下招牌大装规格。", ["含肉", "含麸质", "含蛋奶"], { productId: "36178", serving: "大装" }],
    ["curry_chicken_pizza", "主厨葡式咖喱鸡肉比萨", "酱香", "想换个饼底搭配，可以试葡式咖喱鸡肉。", ["含肉", "含麸质"], { productId: "223466", serving: "普装" }],
    ["curry_beef_pizza", "主厨葡式咖喱菲力牛肉比萨", "酱香", "想选酱味明显的牛肉比萨时，可以试咖喱菲力。", ["含肉", "含麸质"], { productId: "223451", serving: "普装" }],
    ["spinach_cheese_pizza", "奶油芝士小方菠菜比萨", "奶香", "想换成菠菜和奶油芝士口味，可以选这款。", ["含麸质", "含蛋奶"], { productId: "218357", serving: "普装" }],
    ["cheese_feast_pizza", "乳酪大会比萨", "奶香", "想专注尝尝芝士奶香，可以试乳酪大会。", ["含麸质", "含蛋奶"], { productId: "223463", serving: "普装" }],
    ["durian_pineapple_pizza", "榴莲菠菠块块果肉比萨", "果香", "想换成水果风味的比萨，可以试榴莲与菠萝。", ["含麸质", "含蛋奶"], { productId: "223484", serving: "普装" }],
    ["orleans_small", "新奥尔良风情烤肉比萨", "酱香", "想试烤肉风味，可以点适合一人尝鲜的小装。", ["含肉", "含麸质", "含蛋奶"], { productId: "23721", serving: "小装" }],
    ["roast_duck_pizza", "果木香风味烤鸭比萨", "酱香", "想换掉平时的牛肉和鸡肉比萨，可以试烤鸭口味。", ["含肉", "含麸质", "含蛋奶"], { productId: "208434", serving: "普装" }],
    ["seafood_small", "海鲜至尊比萨鳕鱼版", "清鲜", "想吃带鱼肉的比萨时，可以选这款小装。", ["含肉", "含麸质", "含蛋奶"], { productId: "23720", serving: "小装" }],
    ["spicy_beef_pizza", "鲜香麻辣牛上脑比萨", "香辣", "想给牛肉比萨换一个偏麻辣的口味时可以点它。", ["含肉", "含麸质", "辣"], { productId: "223460", serving: "普装" }],
  ]),
  ...meals("必胜客", "pizzahut", pizzaHutMeals, "pizzaHut", pizzaHutLabel, [
    ["pepper_chicken_pasta", "奶油黑椒鸡肉意面", "奶香", "想用奶油和黑胡椒的口味换掉番茄酱，可以选它。", ["含肉", "含麸质", "含蛋奶"], { productId: "212803" }],
    ["bolognese", "经典意式肉酱面", "酱香", "喜欢肉酱拌意面，可以选这款经典口味。", ["含肉", "含麸质"], { productId: "29585" }],
    ["curry_chicken_rice", "葡式咖喱鸡肉饭", "酱香", "想点米饭主食时，可以试试咖喱鸡肉。", ["含肉"], { productId: "219525" }],
    ["spicy_crayfish_pasta", "麻辣小龙虾意面", "香辣", "想吃有辣味的意面，可以尝试小龙虾口味。", ["含肉", "含麸质", "辣"], { productId: "36459" }],
    ["bolognese_lasagna", "层层叠叠番茄肉酱千层面", "酱香", "想换一种面条口感，可以试层叠面皮和番茄肉酱。", ["含肉", "含麸质", "含蛋奶"], { productId: "212608" }],
    ["mushroom_curry_rice", "葡式咖喱菌菇饭", "酱香", "想从咖喱鸡肉饭换成菌菇口味时可以选这道。", [], { productId: "219526" }],
    ["teriyaki_rice", "照烧鸡肉炒饭", "酱香", "想吃偏咸甜口的炒饭，可以点照烧鸡肉。", ["含肉"], { productId: "27706" }],
    ["hungarian_beef_rice", "匈牙利风情牛肉焗饭", "酱香", "想把炒饭换成牛肉焗饭，可以试试这款。", ["含肉"], { productId: "23736" }],
    ["sizzling_beef_rice", "香滋滋牛肉饭", "咸香", "想试新菜单里的牛肉主食，可以选这一份饭。", ["含肉"], { productId: "203938" }],
    ["sirloin_pasta", "西冷牛排意面", "咸香", "想在意面之外搭一份牛排，可以试这道。", ["含肉", "含麸质"], { productId: "215262" }],
  ]),
  ...meals("必胜客", "pizzahut", pizzaHutAutumn, "listed", "2026-09 金秋菜单上市报道 · 堂食供应以门店为准", [
    ["provence_mushroom_pizza", "普罗旺斯风情嫩鸡奶香蘑菇披萨", "奶香", "试试奶油、鸡肉和蘑菇搭配的秋季新口味。", ["含肉", "含麸质", "含蛋奶"]],
    ["california_bbq_pizza", "加州风情蜜汁烤肉披萨", "咸香", "想吃烤肉风味又喜欢酱汁带点甜，可以试这一款。", ["含肉", "含麸质"]],
    ["cheesy_tteokbokki", "明洞小馆风甜辣鸡肉年糕芝士锅", "香辣", "喜欢甜辣年糕，可以试鸡肉加芝士的搭配。", ["含肉", "含蛋奶", "辣"]],
    ["lava_cheeseburger", "必胜熔岩肉酱芝士秘汁牛堡", "酱香", "想从披萨换成牛肉汉堡，可以试肉酱芝士款。", ["含肉", "含麸质", "含蛋奶"]],
    ["madrid_pasta", "马德里风味浓情红烩意面", "酱香", "想换一份红烩酱意面，可以看看秋季菜单这款。", ["含麸质"]],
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
  ...meals("老乡鸡", "laoxiangji", laoxiangjiDinner, "listed", "2026-10-12 晚餐新品报道 · 供应时段和售价以门店为准", [
    ["chicken_broth_maocai", "鸡汤清爽冒菜", "清鲜", "用老母鸡汤搭配几样肉和菜，想换掉红油汤底时可以选这道。", ["含肉"]],
    ["red_oil_maocai", "红油过瘾冒菜", "香辣", "想让冒菜更有辣味时，可以换成红油汤底。", ["含肉", "辣"]],
    ["chicken_dry_noodles", "小炒鸡丁拌面", "酱香", "想用面条换掉米饭，可以试小炒鸡丁浇头。", ["含肉", "含麸质"]],
    ["pickled_beef_noodles", "酸菜爆炒牛肉拌面", "酱香", "试试酸菜和牛肉做的拌面浇头。", ["含肉", "含麸质"]],
    ["mushroom_chicken_broth_noodles", "香菇鸡汤面", "清鲜", "想吃带汤的面时，可以从香菇鸡汤口味开始。", ["含肉", "含麸质"]],
    ["fried_chicken_cutlet", "炸鸡排", "咸香", "喜欢咬开外壳的酥脆感，可以单点鸡排搭餐。", ["含肉", "含麸质"]],
    ["fried_chicken_leg", "炸鸡腿", "咸香", "想吃整只炸鸡腿，可以看看门店晚餐小食。", ["含肉", "含麸质"]],
  ]),
  ...meals("老乡鸡", "laoxiangji", laoxiangjiReceipt, "pinnedPrice", "2026-10-26 公开堂食订单照片 · 门店未公开", [
    ["pickled_beef", "酸菜爆炒牛肉", "酱香", "想吃酸菜牛肉当下饭菜，可以单点这道小碗菜。", ["含肉"], {
      evidenceUrl: laoxiangjiReceiptImage, evidenceSha256: laoxiangjiReceiptSha256, evidencePrice: 22,
    }],
    ["braised_eggplant", "红烧茄子", "酱香", "想加一道软嫩的配菜，可以点红烧茄子。", [], {
      evidenceUrl: laoxiangjiReceiptImage, evidenceSha256: laoxiangjiReceiptSha256, evidencePrice: 9,
    }],
    ["steamed_egg", "农家蒸蛋", "清鲜", "喜欢嫩蛋，可以单点一小碗蒸蛋配饭。", ["含蛋奶"], {
      evidenceUrl: laoxiangjiReceiptImage, evidenceSha256: laoxiangjiReceiptSha256, evidencePrice: 6,
    }],
  ]),
  ...meals("老乡鸡", "laoxiangji", laoxiangjiFoodHall, "report", "2026-01 上海张江会员食集店探店 · 历史堂食价", [
    ["black_bean_fish", "豉汁鱼块", "酱香", "想用豆豉咸香换掉清蒸鱼，可单点鱼块。", ["含肉"], { pricePattern: "豉汁鱼块(\\d+)元/份" }],
    ["tofu_skin_pork", "百叶包肉", "咸香", "试试百叶包裹肉馅的小份菜。", ["含肉"], { pricePattern: "百叶包肉(\\d+)元/份" }],
    ["tomato_eggs", "西红柿炒鸡蛋", "清鲜", "想点熟悉的家常配菜，可以用番茄炒蛋拌饭。", ["含蛋奶"], { pricePattern: "西红柿炒鸡蛋(\\d+)元/份" }],
    ["scallion_chicken", "葱油鸡", "咸香", "想点葱油香明显的鸡肉，可以试这份单点菜。", ["含肉"], { pricePattern: "葱油鸡(\\d+)元/份" }],
    ["sour_golden_fish", "金汤酸鱼", "清鲜", "想加一份酸香的鱼菜，可以点金汤口味。", ["含肉"], { pricePattern: "金汤酸鱼(\\d+)元/份" }],
    ["tomato_mushroom_meatballs", "番茄菌菇肉丸", "清鲜", "试试番茄和菌菇搭配的小份肉丸。", ["含肉"], { pricePattern: "番茄菌菇肉丸(\\d+)元/份" }],
    ["edamame_chicken", "经典毛豆烧鸡", "咸香", "想吃一份带豆香的烧鸡配饭，可以选这道。", ["含肉"], { pricePattern: "经典毛豆烧鸡(\\d+)元/份" }],
  ]),
  ...meals("德克士", "dicos", dicosPost("5335393499092501"), "listed", "2026-08-24 品牌官方发布 · 售价及门店供应待查", [
    ["crispy_drumstick", "咔滋脆皮手枪腿", "咸香", "想吃大块带骨炸鸡腿，可以选手枪腿。", ["含肉", "含麸质"]],
    ["crispy_square_thigh", "嫩汁汁四方腿", "咸香", "想换成整块方形炸腿肉，可以看这款。", ["含肉", "含麸质"]],
    ["crispy_leg", "咔滋脆皮鸡腿", "咸香", "想点一份鸡腿当小食，可以试这款脆皮鸡腿。", ["含肉", "含麸质"]],
  ]),
  ...meals("德克士", "dicos", dicosPost("5336827957084606"), "listed", "2026-08-28 品牌官方发布 · 售价及门店供应待查", [
    ["pineapple_chicken_burger", "火山菠萝现煎鸡腿堡", "果香", "想试菠萝酸甜搭配鸡腿肉，可以选这款汉堡。", ["含肉", "含麸质"]],
    ["coconut_curry_rice", "椰香咖喱鸡腿排饭", "酱香", "想吃米饭时，可以试椰香咖喱搭配鸡腿排。", ["含肉"]],
  ]),
  ...meals("德克士", "dicos", dicosPost("5355321561189964"), "listed", "2026-10-18 品牌官方发布 · 售价及门店供应待查", [
    ["thick_beef_rice_burger", "安格斯厚牛黄金米汉堡", "咸香", "想保留汉堡吃法，可以把面包换成米饼。", ["含肉"]],
  ]),
  ...meals("德克士", "dicos", "https://www.sina.cn/media/2245171881", "listed", "2026-09-14 品牌官方发布 · 售价及门店供应待查", [
    ["thai_curry_rice", "泰酷辣咖喱鸡腿排饭", "香辣", "想给咖喱鸡腿饭换成辣一点的口味，可以选这款。", ["含肉", "辣"]],
  ]),
  ...meals("德克士", "dicos", dicosPost("5340602825970350"), "listed", "2026-09-07 品牌官方发布 · 售价及门店供应待查", [
    ["super_chicken_burger", "超级鸡腿堡", "咸香", "想从熟悉的鸡腿汉堡开始，可以看看这款。", ["含肉", "含麸质"]],
  ]),
  ...meals("德克士", "dicos", dicosSpringReport, "report", "2026-03 品牌开工季历史活动 · 活动已结束", [
    ["crackling_square_thigh", "噼里啪啦四方腿", "咸香", "想尝四方腿系列的另一种做法，可以先核对门店供应。", ["含肉", "含麸质"], {
      pricePattern: "“噼里啪啦四方腿”标价(\\d+(?:\\.\\d{1,2})?)元",
      historicalPromotion: true,
      menuArchived: true,
    }],
  ]),
  ...historicalMeals("塔斯汀", "tastien", tastienStudy + "#page=23", "2025-05 石河子大学论文表3-4 · 中国大陆单品样本，门店未披露",
    tastienStudy, "88ac1388c1a621568bc37b875152b2c2e5da01e29fc348c0f747f3e60d60d41e", "application/pdf", [
      ["spicy_chicken_burger", "香辣鸡腿中国汉堡", "香辣", "想吃现烤堡胚夹炸鸡腿时，试试香辣口味。", ["辣", "含肉", "含麸质", "含蛋奶"], 12],
      ["sichuan_pepper_chicken_burger", "藤椒鸡腿中国汉堡", "藤椒", "换成藤椒调味的鸡腿堡，尝试不同的麻香。", ["辣", "含肉", "含麸质", "含蛋奶"], 12],
      ["beijing_duck_burger", "北京烤鸭中国汉堡", "酱香", "想尝中式馅料的汉堡，可以找北京烤鸭款。", ["含肉", "含麸质"], 18],
      ["bacon_egg_burger", "培根煎蛋中国汉堡", "咸香", "想用煎蛋和培根搭配手擀堡胚，可以选这款。", ["含肉", "含麸质", "含蛋奶"], 13],
      ["beef_burger", "多汁牛肉中国汉堡", "咸香", "试试手擀饼胚和牛肉的搭配。", ["含肉", "含麸质"], 16],
      ["spicy_wings", "香辣鸡翅", "香辣", "配汉堡时可以加一份香辣鸡翅，数量以门店规格为准。", ["辣", "含肉", "含麸质"], 9],
      ["rough_fries", "粗薯", "咸香", "想给主餐加点炸薯条时可以看看这一份。", [], 10],
      ["tata_nuggets", "塔塔鸡块", "咸香", "想加些方便分享的炸鸡块，可以看看这一份。", ["含肉"], 8],
      ["salty_popcorn_chicken", "盐酥鸡米花", "咸香", "想点方便分着吃的鸡肉小食，可以选鸡米花。", ["含肉"], 9],
      ["orleans_roasted_wings", "奥尔良烤翅", "酱香", "想给主餐加鸡翅时，可以看看奥尔良口味。", ["含肉"], 11],
      ["grilled_pineapple_burger", "板烧凤梨中国汉堡", "果香", "想试凤梨的酸甜搭配堡胚，可以看看这款。", ["含麸质"], 17],
    ]),
  ...historicalMeals("达美乐", "dominos", dominoLaunch, "2026-03 至 04 中国大陆活动海报 · 9 寸单份历史价",
    dominoPizzaPoster, "fe9e70ed423bb43ff05806b3298bb9309fbf042f16460644d940a54423e8840e", "image/jpeg", [
      ["meat_sauce_plus_nine", "意式肉酱肉肉PLUS比萨（9寸）", "酱香", "在番茄肉酱基础上加了腊肠和肉粒，适合想吃咸香肉馅的人。", ["含肉", "含麸质", "含蛋奶"], 49],
    ]),
  ...historicalMeals("达美乐", "dominos", dominoLaunch, "2026-03 至 04 中国大陆活动海报 · 每份历史价",
    dominoMealsPoster, "7e39b330a9ec22a030e34d925582e4f4d7d64438f47b4fbd2d0ceaf8fe56d5f4", "image/jpeg", [
      ["satay_chicken_pasta", "南洋椰风沙嗲炸鸡意面", "沙嗲", "不点比萨时可以选椰香沙嗲意面配炸鸡。", ["含肉", "含麸质", "含坚果"], 22],
      ["bacon_cheese_rice", "醇香肉酱培根芝士焗饭", "奶香", "把比萨换成芝士和培根覆盖的焗饭。", ["含肉", "含蛋奶"], 22],
    ]),
  ...meals("达美乐", "dominos", "https://www.smzdm.com/p/172890220/", "report", "2026-04 中国大陆美团外卖样本 · 9 寸券前标价，门店未披露", [
    ["snowball_margherita_nine", "雪球芝士玛格丽特比萨（9寸）", "奶香", "想吃番茄酱和芝士的经典搭配时，可以查这款。", ["含麸质", "含蛋奶"], {
      pageMarker: "达美乐 雪球芝士玛格丽特比萨 9寸",
      pricePattern: "店铺【雪球芝士玛格丽特比萨】售价(\\d+(?:\\.\\d{1,2})?)元",
      priceHistorical: true,
    }],
  ]),
  ...meals("达美乐", "dominos", "https://www.smzdm.com/p/171811892/", "report", "2026-04 中国大陆美团外卖样本 · 9 寸券前标价，门店未披露", [
    ["four_cheese_nine", "四重芝士大满贯比萨（9寸）", "奶香", "想对比几种芝士的味道时，可以选这一款。", ["含麸质", "含蛋奶"], {
      pageMarker: "四重芝士大满贯披萨 9寸",
      pricePattern: "店铺【四重芝士大满贯披萨】售价(\\d+(?:\\.\\d{1,2})?)元",
      priceHistorical: true,
    }],
  ]),
  ...historicalMeals("海底捞", "haidilao", haidilaoStudy + "#page=20", "2025-08 招银国际外送菜单样本 · 中国大陆历史单份价，未含锅底",
    haidilaoStudyMirror, "6356d305f08835ec686a7ddf5b89ccde06d7d0d27cdb8ee60a14b0c812f4ecb9", "application/pdf", [
      ["beef_roll_100g", "捞派肥牛卷（100克）", "鲜香", "想加一小份涮肉时先看这个规格。", ["含肉"], 37],
      ["beef_roll_200g", "捞派肥牛卷（200克）", "鲜香", "想和同伴分涮时可以看较大规格。", ["含肉"], 74],
      ["tripe_100g", "捞派脆脆毛肚（100克）", "脆爽", "想在牛肉之外换一种脆爽口感，可以点毛肚。", ["含肉"], 44],
      ["shrimp_paste_70g", "招牌大颗粒虾滑（70克）", "清鲜", "想加一份虾滑时可以看这一小份规格。", ["含肉"], 37],
      ["lamb_roll_100g", "新西兰羔羊羊排卷（100克）", "鲜香", "想将牛肉换成羊肉时可以试这个规格。", ["含肉"], 39],
      ["fresh_beef_100g", "鲜切嫩肉（100克）", "清鲜", "想比较鲜切肉与牛肉卷的口感，可以选这里的分量。", ["含肉"], 38],
      ["marinated_beef_200g", "捞派滑牛肉（200克）", "鲜香", "想多加一点滑牛肉，可以和同伴分着涮这份。", ["含肉"], 74],
      ["fresh_hanging_tender_100g", "鲜切吊龙（100克）", "清鲜", "想尝更薄的鲜切牛肉时，可以看看吊龙规格。", ["含肉"], 42],
      ["crispy_omasum_100g", "脆脆千层毛肚（100克）", "脆爽", "想换成千层毛肚时，可以选一小份试口感。", ["含肉"], 44],
    ]),
];

const luckinProducts = "https://lkcoffee.com/products?categoryId=0";
const luckinCustomization = "https://www.lkcoffee.com/faq/customization";
const cottiClassicCoffees = "https://www.sina.cn/news/detail/5370530208940621.html";
const cottiCoffeeMenuLabel = "库迪咖啡官方发布 · 中国大陆单杯门店现价待查";
const luckyCoffeeMenuLabel = "幸运咖官网产品介绍 · 中国大陆单杯门店现价待查";
const starbucksDrinks = "https://www.starbucks.com.cn/menu/beverages/";
const starbucksMenuLabel = "星巴克中国官网产品介绍 · 中国大陆";

function coffees(brand, prefix, sourceUrl, menuLabel, entries) {
  return meals(brand, prefix, sourceUrl, "listed", menuLabel,
    entries.map(([id, title, tag, change, dietTags = [], evidence = {}]) => [
      id, title, tag, change, ["含咖啡因", ...dietTags], { category: "COFFEE", ...evidence },
    ]),
  );
}

const coffeeDrinks = [
  ...coffees("茶百道", "chabaidao", "https://www.sina.cn/news/detail/5285446947967394.html",
    "茶百道官方微博 · 1升装 · 门店供应及现价待核对", [
      ["lemon_sparkling_americano_liter", "1升柠没事气泡美式", "青柠气泡咖啡",
        "想选大杯青柠气泡咖啡，可以认准1升规格。", [],
        { listingMarker: "茶百道官方微博", observedOn: "2026-04-08" }],
    ]),
  ...coffees("瑞幸咖啡", "luckin", luckinProducts, "瑞幸咖啡官网产品介绍 · 中国大陆单杯门店现价待查", [
    ["coconut_latte", "生椰拿铁", "椰香", "想试椰浆和浓缩咖啡的搭配，可以选这款。"],
    ["classic_latte", "拿铁", "奶香", "想喝牛奶与意式浓缩搭配的奶咖，可以从拿铁开始。", ["含蛋奶"]],
    ["velvet_latte", "丝绒拿铁", "奶香", "想把普通拿铁换成口感厚一点的奶咖，可以看看丝绒款。", ["含蛋奶"]],
    ["light_coconut_jasmine_latte", "轻椰茉莉拿铁", "花香", "喜欢茉莉茶香，也想喝到浓缩咖啡，可以试这杯。"],
    ["jasmine_latte", "茉莉花香拿铁", "花香", "想在咖啡里换一点茉莉花香，可以看这款。", ["含蛋奶"]],
    ["butter_latte", "小黄油拿铁", "奶香", "喜欢黄油风味，可以试这种奶咖。", ["含蛋奶"]],
    ["thai_yuen_yeung_latte", "泰奶鸳鸯拿铁", "茶香", "想同时喝到泰式红茶与浓缩咖啡，可以试试鸳鸯款。", ["含蛋奶"]],
    ["mini_cheese_latte", "小奶酪拿铁", "奶香", "想在牛奶和浓缩咖啡外再尝一点奶酪香，可以选这款。", ["含蛋奶"]],
  ]),
  ...coffees("瑞幸咖啡", "luckin", luckinCustomization, "瑞幸咖啡官网点单说明 · 中国大陆单杯门店现价待查", [
    ["standard_americano", "标准美式", "咖香", "想喝浓缩咖啡加水的经典黑咖啡，可以选标准美式。"],
    ["strong_americano", "加浓美式", "咖香", "想试比标准美式更浓的咖啡风味，可以选加浓款。"],
  ]),
  ...coffees("库迪咖啡", "cotti", cottiClassicCoffees, cottiCoffeeMenuLabel, [
    ["classic_latte", "经典拿铁", "奶香", "想喝牛奶和咖啡味平衡的热饮，可以选经典拿铁。", ["含蛋奶"]],
    ["flat_white", "精萃澳白", "咖香", "想喝咖啡风味较浓的奶咖，可以试试澳白。", ["含蛋奶"]],
    ["cappuccino", "卡布奇诺", "奶香", "想换成奶泡更明显的热咖啡，可以选卡布奇诺。", ["含蛋奶"]],
  ]),
  ...coffees("库迪咖啡", "cotti", "https://www.sina.cn/news/detail/5367630925661121.html", cottiCoffeeMenuLabel, [
    ["yirgacheffe_americano", "SOE耶加雪菲美式", "咖香", "喜欢花香和柑橘调的黑咖啡，可以看看这款美式。"],
  ]),
  ...coffees("库迪咖啡", "cotti", "https://www.sina.cn/news/detail/5370877312763160.html", cottiCoffeeMenuLabel, [
    ["mango_coconut_latte", "芒芒生打椰拿铁", "果香", "想试芒果、厚椰乳和咖啡的搭配，可以看看这杯。", ["含蛋奶"]],
  ]),
  ...coffees("幸运咖", "luckycup", "https://www.xingyunka.com/product", luckyCoffeeMenuLabel, [
    ["guava_iced_latte", "芭乐冰拿铁", "果香", "想给冰拿铁加一点芭乐风味，可以看看这款。", ["含蛋奶"]],
    ["green_grape_iced_coffee", "青提冰萃咖", "果香", "想换清爽的青提风味咖啡，可以试试这杯。"],
    ["shaken_coconut_americano", "摇摇冰椰美式", "椰香", "想尝椰香风味的冰美式，可以看这款。"],
  ]),
  ...coffees("幸运咖", "luckycup", "https://www.sina.cn/news/detail/5290170514936793.html",
    "幸运咖官方发布 · 中国大陆单杯门店现价待查", [
      ["coconut_latte", "椰椰拿铁", "椰香", "想尝椰香和阿拉比卡咖啡的搭配，可以试这杯。"],
    ]),
  ...[
    ["caffe_americano", "美式咖啡", "（热/冷）", "咖香", "想直接尝浓缩咖啡加水的风味，可以选美式。"],
    ["caffe_latte", "拿铁", "（热/冷）", "奶香", "想喝浓缩咖啡、牛奶和轻奶泡搭配的经典奶咖，可以选拿铁。", ["含蛋奶"]],
    ["flat_white", "馥芮白", "™", "咖香", "想试风味浓郁的精萃浓缩奶咖，可以选馥芮白。", ["含蛋奶"]],
    ["cappuccino", "卡布奇诺", "（热/冷）", "奶香", "想换成奶泡更厚的咖啡，可以选卡布奇诺。", ["含蛋奶"]],
    ["caramel_macchiato", "焦糖玛奇朵", "（热/冷）", "焦糖香", "喜欢有糖浆甜味的浓缩奶咖，可以看玛奇朵。", ["含蛋奶"]],
    ["caffe_mocha", "摩卡", "（热/冷)", "巧克力香", "想在牛奶咖啡里加一点巧克力风味，可以选摩卡。", ["含蛋奶"]],
    ["espresso", "浓缩咖啡", "", "咖香", "想直接尝咖啡的香气和尾韵，可以选一份浓缩。"],
    ["hazelnut_flavored_latte", "榛果风味拿铁", "（热/冷）", "坚果香", "想在经典牛奶拿铁里加一点榛果风味，可以选这杯。", ["含蛋奶"]],
    ["vanilla_flavored_latte", "香草风味拿铁", "（热/冷）", "香草香", "偏爱香草糖浆的甜香时，可以看看这款拿铁。", ["含蛋奶"]],
  ].flatMap(([id, title, headingSuffix, tag, change, dietTags]) => {
    const url = starbucksDrinks + "espresso/" + id.replaceAll("_", "-") + "/";
    const serving = headingSuffix.includes("热/冷") ? "热饮或冰饮" : "杯型待核对";
    return coffees("星巴克", "starbucks", url, starbucksMenuLabel + " · " + serving + " · 门店现价待查", [
      [id, title, tag, change, dietTags, { listingHeading: title + headingSuffix }],
    ]);
  }),
  ...coffees("星巴克", "starbucks", starbucksDrinks + "cold-brew/",
    "星巴克中国官网冷萃系列 · 冰饮 · 中国大陆限量供应，门店现价待查", [
      ["cold_brew", "冷萃冰咖啡", "咖香", "想尝低温慢萃的黑咖啡，可以先查看门店是否供应冷萃。", [],
        { listingMarker: "全国门店限量供应中" }],
    ]),
];

export function menuSheet(brand, prefix, category, sheetId, sha256, entries) {
  const sourceUrl = "https://github.com/xiaoyuan1021/try-something-different/blob/v0.11.0/app/src/main/assets/menu-sheets/" +
    encodeURIComponent(sheetId) + ".jpg";
  const menuLabel = "用户提供的" + brand + "菜单图鉴 · 品名参考，门店现价待核对";
  return entries.map(([id, title, primaryTag, change, dietTags = []]) => ({
    id: "chain_" + prefix + "_" + id,
    brand, title, category, primaryTag, change, dietTags, sourceUrl, menuLabel,
    parser: "menuSheet",
    evidenceAsset: sheetId,
    evidenceSha256: sha256,
  }));
}

const menuSheetSources = [
  ...chabaidaoSheetMenu(menuSheet),
  ...mixueSheetMenu(menuSheet),
  ...homestyleSheetMenu(menuSheet),
  ...storeSheetMenu(menuSheet),
  ...grandpaSheetSources(menuSheet),
  ...menuSheet("沙县小吃", "shaxian", "MEAL", "shaxian-01",
    "9dab303b390139c29d8ab6ecd1745a41d121048f4b5926e393eae0f69a1e237b", [
      ["plain_wontons", "美味净云吞", "云吞", "想单吃云吞，可以看看这款，并问清门店的馅料。", ["含麸质"]],
      ["peanut_sauce_noodles", "花生酱拌面", "花生香", "想吃花生酱拌的干面，可以按这个名字找。", ["含麸质"]],
      ["egg_noodle_soup", "鸡蛋面", "面食", "想吃一碗配鸡蛋的面，可以先看看门店的做法。", ["含蛋奶", "含麸质"]],
      ["chicken_leg_noodles", "鸡腿面", "面食", "想把鸡腿饭换成面，可以看看鸡腿面。", ["含肉", "含麸质"]],
      ["duck_leg_noodles", "鸭腿面", "面食", "想吃鸭腿又想点面，可以看这款。", ["含肉", "含麸质"]],
      ["spicy_chicken_rice", "辣子鸡米饭", "辣味盖饭", "想吃带点辣味的鸡肉配饭，可以看这款。", ["辣", "含肉"]],
      ["kung_pao_chicken_rice", "宫保鸡丁米饭", "鸡丁盖饭", "想点宫保风味的鸡丁配米饭时，可以选这道。", ["含肉"]],
      ["beef_brisket_rice", "牛腩饭", "盖饭", "想换成牛腩配饭，可以先确认门店提供的是饭。", ["含肉"]],
    ]),
  ...menuSheet("沙县小吃", "shaxian", "MEAL", "shaxian-02",
    "83acab94029865476e1a82e919363a58fe09130fb12bb6cfab608363d6ad8767", [
      ["braised_pork_trotter_rice", "红烧猪脚饭", "红烧盖饭", "想吃红烧猪脚配米饭，可以看看当餐的供应。", ["含肉"]],
      ["beijing_bean_sauce_noodles", "老北京炸酱面", "酱香", "想换成炸酱拌面，可以按这个名字找。", ["含麸质"]],
      ["xiaolongbao", "小笼包", "蒸点", "想点一笼蒸包，可以先问清馅料和个数。", ["含麸质"]],
      ["sour_spicy_noodles", "酸辣粉", "酸辣", "想吃酸辣口的粉，可以问门店能不能调辣度。", ["辣"]],
      ["preserved_mustard_pork_rice", "梅菜扣肉饭", "盖饭", "想吃梅菜和扣肉配饭，可以看看门店的份量。", ["含肉"]],
      ["beer_duck_rice", "啤酒鸭米饭", "鸭肉盖饭", "想换一种鸭肉盖饭，可以看看有没有啤酒鸭。", ["含肉"]],
    ]),
  ...menuSheet("沙县小吃", "shaxian", "MEAL", "shaxian-03",
    "5404d013dfadb2ce58074b56894e5c7cf2a80468eebaf60c5c904280fd875ef3", [
      ["egg_fried_rice_noodles", "蛋炒米粉", "炒粉", "想吃细米粉配鸡蛋，可以找蛋炒米粉。", ["含蛋奶"]],
      ["steamed_dumplings", "蒸饺", "蒸点", "想吃一笼蒸饺，可以先问清馅料和一份有几个。", ["含麸质"]],
      ["egg_fried_flat_rice_noodles", "蛋炒河粉", "炒粉", "想吃宽河粉和鸡蛋干炒，可以找蛋炒河粉。", ["含蛋奶"]],
      ["tossed_wontons", "香拌云吞", "云吞", "想尝拌着吃的云吞，可以问清馅料和拌汁。", ["含麸质"]],
      ["braised_pork_rib_rice", "红烧排骨饭", "红烧盖饭", "想吃红烧排骨配米饭，可以先看看门店供应。", ["含肉"]],
      ["pork_tripe_noodles", "猪肚汤面", "汤面", "想换一种猪肚浇头的汤面，可以点猪肚汤面。", ["含肉", "含麸质"]],
      ["pork_heart_noodles", "猪心汤面", "汤面", "想尝猪心配汤面，可以先问这家有没有。", ["含肉", "含麸质"]],
      ["silkie_chicken_noodles", "乌鸡面", "面食", "想把鸡腿面换成乌鸡口味，可以看这款。", ["含肉", "含麸质"]],
    ]),
  ...menuSheet("茉莉奶白", "molly", "FRUIT_TEA", "molly-02",
    "67a2dd57720b5943dd5a566da46ae7d0dbcb54be69b864f72cf08a2ce43255ed", [
      ["qilan_cream_grape", "奇兰奶霜葡萄", "葡萄香", "喜欢葡萄和奶霜叠在一起的口感，可以看看这杯。"],
      ["qilan_grape_iced_tea", "奇兰葡萄冰茶", "葡萄香", "想喝冰镇葡萄茶，可以按这个名字找。"],
    ]),
  ...menuSheet("茉莉奶白", "molly", "MILK_TEA", "molly-02",
    "67a2dd57720b5943dd5a566da46ae7d0dbcb54be69b864f72cf08a2ce43255ed", [
      ["jasmine_mint_chocolate", "茉莉薄巧", "薄荷巧克力", "喜欢清凉薄荷和巧克力的搭配，可以尝尝茉莉薄巧。"],
      ["mint_chocolate_chip_shake", "薄巧碎碎奶昔", "薄荷巧克力", "想换成奶昔口感，可以试试薄巧碎碎奶昔。"],
      ["jasmine_mint_chocolate_foam", "茉莉薄巧奶芙", "薄荷巧克力", "想尝茉莉薄巧配奶芙，可以选这杯。"],
    ]),
  ...menuSheet("茉莉奶白", "molly", "MILK_TEA", "molly-03",
    "3bc4941b23dbbe691abd7c2d0308b944de249633eeee68357d1d81bcec87ef61", [
      ["matcha_bailan", "抹茶白兰", "抹茶", "想在白兰风味里尝到抹茶，可以看这杯。"],
      ["pistachio_jasmine_coconut", "开心果茉莉椰", "开心果", "想尝开心果、茉莉和椰香的搭配，可以选这款。"],
      ["matcha_jasmine_salted_cheese", "抹茶茉莉咸酪乳", "咸酪乳", "喜欢抹茶配咸酪乳，也想要茉莉香，可以选这款。"],
      ["matcha_zhenwang", "抹茶针王", "抹茶", "想尝针王系列搭配抹茶的口味，可以选抹茶针王。"],
    ]),
  ...menuSheet("茉莉奶白", "molly", "FRUIT_TEA", "molly-03",
    "3bc4941b23dbbe691abd7c2d0308b944de249633eeee68357d1d81bcec87ef61", [
      ["zhenwang_apple", "针王苹果", "苹果香", "想尝针王系列的苹果口味，可以看看这杯。"],
    ]),
  ...menuSheet("茉莉奶白", "molly", "FRUIT_TEA", "molly-04",
    "06a62e8410279867679bc8e956b53de483fb8e875ea0d7ef9fe6baf7f0677ad2", [
      ["gardenia_longan_water_chestnut", "栀香龙眼马蹄", "龙眼", "想尝龙眼和马蹄的搭配，可以看看这杯。"],
      ["zhenwang_peach", "针王蜜桃", "蜜桃香", "喜欢蜜桃风味，可以在针王系列里找这款。"],
    ]),
  ...menuSheet("茉莉奶白", "molly", "MILK_TEA", "molly-04",
    "06a62e8410279867679bc8e956b53de483fb8e875ea0d7ef9fe6baf7f0677ad2", [
      ["matcha_gardenia_salted_cheese", "抹茶栀子咸酪乳", "咸酪乳", "想尝栀子花香的抹茶咸酪乳，可以点这杯。"],
      ["pistachio_orchid", "开心小兰花", "花香", "喜欢杯口带碎粒的茶饮，可以对照菜单看看开心小兰花。"],
      ["jasmine_zhenwang", "茉莉针王", "茉莉香", "想喝茉莉花香，可以看看这款茉莉针王。"],
    ]),
  ...menuSheet("茉莉奶白", "molly", "PURE_TEA", "molly-05",
    "80362d2acf227562645812415b25a41535ab50c4e641b166ce098eebe017d2a9", [
      ["zhenwang_iced_tea", "针王冰茶", "茶香", "想喝针王系列的冰茶，可以看这杯。"],
    ]),
  ...menuSheet("茉莉奶白", "molly", "FRUIT_TEA", "molly-05",
    "80362d2acf227562645812415b25a41535ab50c4e641b166ce098eebe017d2a9", [
      ["jasmine_coconut_iced_tea", "茉莉椰冰茶", "椰香", "想在茉莉冰茶里尝到椰香，可以找这款。"],
      ["zhenwang_longan_amla", "针王龙眼油柑", "龙眼", "想试龙眼配油柑的果茶，可以选针王龙眼油柑。"],
      ["green_mango_wampee_iced_tea", "青芒黄皮冰茶", "青芒", "想尝青芒和黄皮搭配的果香，可以看看这款冰茶。"],
      ["green_mango_pomelo_olive", "青芒香柚橄榄", "青芒", "想换一杯青芒配香柚和橄榄的饮品，可以看看这款。"],
    ]),
];

export const sources = [...teas, ...expandedTeas, ...restaurants, ...coffeeDrinks, ...menuSheetSources];
