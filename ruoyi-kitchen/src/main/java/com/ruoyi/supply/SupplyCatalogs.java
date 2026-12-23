package com.ruoyi.supply;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.DeserializationFeature;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.ruoyi.supply.SupplyTypes.*;

@Component
public class SupplyCatalogs {
    static final Catalog EMPTY = new Catalog(List.of(), List.of());
    private final ObjectMapper json;

    public SupplyCatalogs(ObjectMapper mapper) {
        json = mapper.copy().disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
                .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES);
    }

    SupplyController.Edit readEdit(JsonNode input) {
        if (!input.path("revision").isIntegralNumber()) throw new IllegalArgumentException("缺少有效的目录版本号");
        try {
            return json.treeToValue(input, SupplyController.Edit.class);
        } catch (IOException e) {
            throw new IllegalArgumentException("请核对目录字段和数据类型，库存包数及版本必须为整数");
        }
    }

    Catalog sample() {
        try (var in = new ClassPathResource("supply/demo.json").getInputStream()) {
            return json.readValue(in, Catalog.class);
        } catch (IOException e) {
            throw new IllegalStateException("无法读取供应链示例", e);
        }
    }

    // 规格或配方变更必须可追溯。导入目录不能越过审批修改已经在用的配方明细。
    static void checkEdit(Catalog previous, Catalog next) {
        SupplyAnalyzer.validate(next);
        Map<String, Material> materials = byCode(next.materials(), Material::code);
        for (var old : previous.materials()) {
            Material m = materials.get(old.code());
            if (m == null) throw new IllegalArgumentException("不能删除已有原料 " + old.code());
            if (!old.unit().equals(m.unit()) || !old.category().equals(m.category())
                    || !old.brand().equals(m.brand()) || !old.supplier().equals(m.supplier())
                    || !old.name().equals(m.name()))
                throw new IllegalArgumentException("原料身份、供应商或基础单位变更时，请新增编码并申请替代 " + old.code());
            boolean changed = !same(old.packSize(), m.packSize()) || !same(old.sodium(), m.sodium())
                    || !Objects.equals(old.ingredients(), m.ingredients()) || !Objects.equals(old.allergens(), m.allergens());
            if (changed && old.specVersion().equals(m.specVersion()))
                throw new IllegalArgumentException("请更新原料规格版本 " + old.code());
        }
        var recipes = byCode(next.recipes(), Recipe::code);
        for (Recipe old : previous.recipes()) {
            Recipe r = recipes.remove(old.code());
            if (r == null || !old.type().equals(r.type()) || !sameItems(old, r))
                throw new IllegalArgumentException("已有配方不能删除或直接改用料，请走替代审批 " + old.code());
            boolean edit = !old.name().equals(r.name()) || !old.stores().equals(r.stores());
            if (r.version() != old.version() + (edit ? 1 : 0))
                throw new IllegalArgumentException("配方版本应随名称或门店变更递增一次 " + old.code());
        }
        if (recipes.values().stream().anyMatch(r -> r.version() != 1))
            throw new IllegalArgumentException("新增配方版本必须为 1");
    }

    private static boolean same(BigDecimal a, BigDecimal b) {
        return a == b || a != null && b != null && a.compareTo(b) == 0;
    }

    private static boolean sameItems(Recipe a, Recipe b) {
        if (a.items().size() != b.items().size()) return false;
        var items = byCode(b.items(), Item::code);
        return a.items().stream().allMatch(item -> {
            Item other = items.get(item.code());
            return other != null && same(item.quantity(), other.quantity()) && item.unit().equals(other.unit());
        });
    }

    private static <T> Map<String, T> byCode(List<T> values, Function<T, String> key) {
        return values.stream().collect(Collectors.toMap(key, Function.identity()));
    }

    static Catalog replace(Catalog current, Analysis analysis) {
        Set<String> direct = Set.copyOf(analysis.impact().directRecipes());
        List<Recipe> recipes = current.recipes().stream().map(r -> {
            if (!direct.contains(r.code())) return r;
            var items = r.items().stream().map(i -> i.code().equals(analysis.source().code())
                    ? new Item(analysis.target().code(), i.quantity(), i.unit()) : i).toList();
            return new Recipe(r.code(), r.name(), r.type(), Math.addExact(r.version(), 1), items, r.stores());
        }).toList();
        var result = new Catalog(current.materials(), recipes);
        SupplyAnalyzer.validate(result);
        return result;
    }
}
