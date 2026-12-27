package com.ruoyi.supply;

import java.util.*;
import java.util.regex.Pattern;

/** 只传递受控字段，不把整段用户问题发送到检索服务。 */
enum SpecField {
    SODIUM("钠", "钠 钠含量 营养成分表 毫克 mg"),
    ALLERGEN("过敏|致敏", "过敏原 致敏物质 过敏提示"),
    INGREDIENTS("配料|原辅料|(?<!营养)成分|食品添加剂", "配料表 配料 原辅料 食品添加剂"),
    NUTRITION("营养成分|营养表", "营养成分表 营养表 能量 蛋白质 脂肪 钠"),
    STORAGE("储存|贮存|储藏|保存|存放|冷藏|冷冻|常温", "储存条件 贮存 保存方式 存放温度 冷藏"),
    NET_CONTENT("净含量|净重|净容量", "净含量 净重 净容量 包装规格"),
    USAGE("用量|添加量|使用量|添加比例", "用量 建议用量 添加量 使用量 添加比例"),
    GENERAL("规格书|说明书|原文|证据", "");

    final Pattern pattern;
    final String query;
    final List<String> keywords;

    SpecField(String terms, String query) {
        this.pattern = Pattern.compile(terms);
        this.query = query;
        this.keywords = List.of(query.split(" "));
    }

    static List<SpecField> detect(String question) {
        Map<SpecField, Integer> positions = new EnumMap<>(SpecField.class);
        for (var field : values()) {
            if (field == GENERAL) continue;
            var match = field.pattern.matcher(question);
            if (match.find()) positions.put(field, match.start());
        }
        // “营养成分表里的钠”只需查一次。
        if (positions.containsKey(SODIUM)) positions.remove(NUTRITION);
        return positions.entrySet().stream().sorted(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey).toList();
    }
}
