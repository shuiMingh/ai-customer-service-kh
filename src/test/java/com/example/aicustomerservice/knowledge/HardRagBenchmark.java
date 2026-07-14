package com.example.aicustomerservice.knowledge;

import java.util.ArrayList;
import java.util.List;

/**
 * Deterministic synthetic benchmark with deliberately similar products and policies.
 * The corpus is generated in code so that it can be scaled without maintaining dozens
 * of almost-identical fixture files.
 */
final class HardRagBenchmark {

    private static final List<Product> PRODUCTS = List.of(
            new Product("X1", "星海一号", 4680, 33, 0, "6.5 英寸 OLED 120Hz", "IP68", 12, 7, "不支持无线充电", "专注模式"),
            new Product("X1 Pro", "星海一号专业版", 4860, 66, 20, "6.78 英寸 LTPO OLED 120Hz", "IP68", 18, 15, "支持 20W 无线充电", "卫星短信"),
            new Product("X1 Air", "星海一号轻薄版", 4380, 45, 15, "6.6 英寸 OLED 120Hz", "IP67", 12, 7, "支持 15W 无线充电", "轻装模式"),
            new Product("X1 Lite", "星海一号青春版", 5000, 33, 0, "6.67 英寸 LCD 90Hz", "IP54", 12, 7, "不支持无线充电", "长辈模式"),
            new Product("Y2", "远航二代", 5200, 45, 15, "6.7 英寸 OLED 120Hz", "IP67", 12, 30, "支持 15W 无线充电", "户外模式"),
            new Product("Y2 Plus", "远航二代增强版", 5500, 66, 0, "6.8 英寸 OLED 144Hz", "IP68", 18, 15, "不支持无线充电", "露营模式"),
            new Product("Y2 SE", "远航二代特别版", 5100, 45, 10, "6.7 英寸 OLED 120Hz", "IP67", 12, 15, "支持 10W 无线充电", "骑行模式"),
            new Product("T8", "天际八号", 8200, 45, 0, "11 英寸 LCD 120Hz", "IP52", 12, 7, "不支持无线充电", "课堂模式"),
            new Product("T8 Pro", "天际八号专业版", 9000, 80, 15, "12.4 英寸 OLED 144Hz", "IP54", 24, 15, "支持 15W 无线充电", "桌面模式"),
            new Product("T8 Mini", "天际八号迷你版", 6500, 33, 0, "8.8 英寸 LCD 120Hz", "IP52", 12, 7, "不支持无线充电", "阅读模式"),
            new Product("M5", "山岳五号", 6000, 45, 0, "6.8 英寸 LCD 120Hz", "IP68", 18, 15, "不支持无线充电", "手套模式"),
            new Product("M5s", "山岳五号轻享版", 5800, 33, 0, "6.7 英寸 LCD 90Hz", "IP67", 12, 7, "不支持无线充电", "省电模式"),
            new Product("M5 Pro", "山岳五号专业版", 6200, 80, 20, "6.8 英寸 OLED 144Hz", "IP69", 24, 30, "支持 20W 无线充电", "冰雪模式"),
            new Product("Nova 7", "新星七号", 4800, 66, 15, "6.6 英寸 OLED 120Hz", "IP67", 12, 15, "支持 15W 无线充电", "演出模式"),
            new Product("Nova 7 SE", "新星七号特别版", 5000, 45, 0, "6.6 英寸 OLED 90Hz", "IP54", 12, 7, "不支持无线充电", "简洁模式"),
            new Product("Nova 7 Pro", "新星七号专业版", 5100, 100, 30, "6.78 英寸 LTPO OLED 144Hz", "IP68", 24, 30, "支持 30W 无线充电", "摄影模式"),
            new Product("C3", "云舟三号", 4500, 33, 10, "6.4 英寸 OLED 90Hz", "IP65", 12, 15, "支持 10W 无线充电", "通勤模式"),
            new Product("C3 Max", "云舟三号大屏版", 5600, 66, 0, "7.0 英寸 OLED 120Hz", "IP67", 18, 15, "不支持无线充电", "车载模式")
    );

    private HardRagBenchmark() {
    }

    static Suite create() {
        List<SeedDocument> documents = new ArrayList<>();
        List<RagEvaluator.EvaluationCase> cases = new ArrayList<>();

        for (int index = 0; index < PRODUCTS.size(); index++) {
            Product product = PRODUCTS.get(index);
            Product previous = PRODUCTS.get((index + PRODUCTS.size() - 1) % PRODUCTS.size());
            Product next = PRODUCTS.get((index + 1) % PRODUCTS.size());

            String manualFile = slug(product.model()) + "-manual.md";
            String serviceFile = slug(product.model()) + "-service.md";
            String faqFile = slug(product.model()) + "-faq.md";

            documents.add(new SeedDocument(manualFile, "商品说明书", manual(product, previous, next)));
            documents.add(new SeedDocument(serviceFile, "售后规则", service(product, previous, next)));
            documents.add(new SeedDocument(faqFile, "FAQ", faq(product, previous, next)));

            cases.add(testCase("只看参数定位机型：" + product.battery() + "mAh 电池、" + product.wired() + "W 有线充电，屏幕为 " + product.screen() + "。", "商品说明书", manualFile));
            cases.add(testCase(product.alias() + "的防护等级是什么？能否按 " + product.water() + " 的条件使用？", "商品说明书", manualFile));
            cases.add(testCase("别把 " + product.model() + " 和 " + next.model() + " 混在一起，前者到底是：" + product.wirelessText() + "？", "商品说明书", manualFile));
            cases.add(testCase("我买的是 " + product.alias() + "，想确认它有没有 " + product.wireless() + "W 无线充电能力。", "商品说明书", manualFile));

            cases.add(testCase(product.model() + " 整机有限保修是 " + product.warrantyMonths() + " 个月吗？", "售后规则", serviceFile));
            cases.add(testCase("签收 " + product.replacementDays() + " 天后发现 " + product.alias() + " 非人为故障，适用哪份换货条款？", "售后规则", serviceFile));
            cases.add(testCase("不要引用 " + previous.model() + " 的售后政策；" + product.model() + " 私拆和液体损坏是否免费维修？", "售后规则", serviceFile));

            cases.add(testCase(product.alias() + "怎样开启“" + product.mode() + "”？", "FAQ", faqFile));
            cases.add(testCase("常见问题里，" + product.model() + " 的“" + product.mode() + "”在低电量时会自动退出吗？", "FAQ", faqFile));
            cases.add(testCase("我问的是 " + product.model() + "，不是 " + next.model() + "：原装充电器丢失后应选多少瓦的 PD 适配器？", "FAQ", faqFile));
        }

        return new Suite(List.copyOf(documents), List.copyOf(cases));
    }

    private static RagEvaluator.EvaluationCase testCase(String query, String expectedCategory, String fileName) {
        return new RagEvaluator.EvaluationCase(query, expectedCategory, 5, List.of(fileName));
    }

    private static String manual(Product p, Product previous, Product next) {
        return """
                # %s（%s）产品说明书

                本文档仅适用于 %s，不能套用同系列其他后缀型号的参数。设备内置 %dmAh 电池，支持 %dW USB-C PD 有线充电。无线能力结论：%s。

                显示与防护：%s，机身实验室防护等级为 %s。防护能力会随使用磨损下降，液体损坏不属于标准保修。

                易混淆提示：%s 的电池为 %dmAh，%s 的有线功率为 %dW；这些数字只是相邻型号对照，不是 %s 的规格。检索时必须以本页标题对应的型号为准。

                安全提示：海水、温泉、蒸汽房和高速水流均超出测试条件。充电口潮湿时不要充电，也不要仅依据宣传名称判断无线充电能力。

                型号校验码：SPEC-%s-%d-%d。若问题同时出现多个型号，应根据“前者”“后者”和否定描述确认目标，而不是简单匹配出现次数。
                """.formatted(p.model(), p.alias(), p.model(), p.battery(), p.wired(), p.wirelessText(), p.screen(), p.water(),
                previous.model(), previous.battery(), next.model(), next.wired(), p.model(), slug(p.model()).toUpperCase(), p.battery(), p.wired());
    }

    private static String service(Product p, Product previous, Product next) {
        return """
                # %s 售后服务细则

                %s 整机有限保修期为 %d 个月，自有效购机凭证日期起计算。签收后 %d 天内确认非人为性能故障，可按检测结论申请换货；超过期限按维修流程处理。

                免费服务不包含：进液、摔裂、挤压、私自拆机、非授权维修、序列号损毁以及使用不合规电源造成的故障。标称 %s 并不表示液体损坏可以免费维修。

                易混淆政策：%s 的保修期是 %d 个月，%s 的换货观察期是 %d 天。上述两条是反例，不适用于当前标题中的 %s。

                送修时需提供设备、购机凭证和可识别序列号。数据备份由用户自行完成。售后条款编号 SERVICE-%s-%dM-%dD。
                """.formatted(p.model(), p.alias(), p.warrantyMonths(), p.replacementDays(), p.water(), previous.model(), previous.warrantyMonths(),
                next.model(), next.replacementDays(), p.model(), slug(p.model()).toUpperCase(), p.warrantyMonths(), p.replacementDays());
    }

    private static String faq(Product p, Product previous, Product next) {
        return """
                # %s 常见问题

                问：%s 的特色功能是什么？答：在“设置—场景助手”中可以开启“%s”。电量低于 10%% 时该模式会提示节能，但不会自动退出。

                问：原装适配器遗失怎么办？答：为 %s 选择支持 PD 协议、额定功率不低于 %dW 的合规适配器；更高标称功率不会让设备超过自身上限。

                相似问题排除：%s 使用“%s”，%s 使用“%s”。它们出现在本页只是为了帮助辨别，不代表这些模式属于 %s。

                问：无线充电怎么判断？答：本型号结论仍以说明书为准，即%s。FAQ 编号 FAQ-%s-%s。
                """.formatted(p.model(), p.alias(), p.mode(), p.model(), p.wired(), previous.model(), previous.mode(), next.model(), next.mode(),
                p.model(), p.wirelessText(), slug(p.model()).toUpperCase(), p.mode());
    }

    private static String slug(String value) {
        return value.toLowerCase().replace(' ', '-');
    }

    record Suite(List<SeedDocument> seedDocuments, List<RagEvaluator.EvaluationCase> cases) {
    }

    record SeedDocument(String fileName, String category, String content) {
    }

    private record Product(
            String model,
            String alias,
            int battery,
            int wired,
            int wireless,
            String screen,
            String water,
            int warrantyMonths,
            int replacementDays,
            String wirelessText,
            String mode
    ) {
    }
}
