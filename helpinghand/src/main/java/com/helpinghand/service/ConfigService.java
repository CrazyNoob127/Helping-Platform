package com.helpinghand.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.helpinghand.common.BusinessException;
import com.helpinghand.entity.SysConfig;
import com.helpinghand.mapper.SysConfigMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 平台配置：管理端「系统设置」直接读写 sys_config，匹配算法也按这里的权重运行。
 */
@Service
@RequiredArgsConstructor
public class ConfigService {

    /** 默认配置，表里没有的键用这里的值兜底 */
    private static final Map<String, String> DEFAULTS = new LinkedHashMap<>();

    static {
        DEFAULTS.put("platformName", "搭把手");
        DEFAULTS.put("slogan", "有急难，身边帮");
        DEFAULTS.put("servicePhone", "400-820-1234");
        DEFAULTS.put("serviceEmail", "support@dashou.demo");
        DEFAULTS.put("serviceTime", "09:00 - 21:00");
        DEFAULTS.put("weightDistance", "35");
        DEFAULTS.put("weightSkill", "30");
        DEFAULTS.put("weightRating", "15");
        DEFAULTS.put("weightCompleted", "10");
        DEFAULTS.put("weightIdle", "10");
        DEFAULTS.put("matchThreshold", "60");
        DEFAULTS.put("autoMatch", "true");
        DEFAULTS.put("urgentFirst", "true");
        DEFAULTS.put("messagePush", "true");
        DEFAULTS.put("dailyReport", "true");
        DEFAULTS.put("reviewAudit", "false");
    }

    private static final List<String> WEIGHT_KEYS =
            List.of("weightDistance", "weightSkill", "weightRating", "weightCompleted", "weightIdle");

    private final SysConfigMapper configMapper;

    /** 全量配置：默认值 + 数据库覆盖值 */
    public Map<String, String> all() {
        Map<String, String> result = new LinkedHashMap<>(DEFAULTS);
        for (SysConfig config : configMapper.selectList(null)) {
            if (result.containsKey(config.getConfigKey()) && config.getConfigValue() != null) {
                result.put(config.getConfigKey(), config.getConfigValue());
            }
        }
        return result;
    }

    @Transactional
    public Map<String, String> save(Map<String, String> payload) {
        if (payload == null || payload.isEmpty()) {
            throw new BusinessException("config.empty");
        }
        // 先校验合并后的权重合计，避免存进半套参数
        Map<String, String> merged = all();
        payload.forEach((key, value) -> {
            if (DEFAULTS.containsKey(key) && value != null) {
                merged.put(key, value.trim());
            }
        });
        int total = 0;
        for (String key : WEIGHT_KEYS) {
            try {
                total += Integer.parseInt(merged.get(key));
            } catch (NumberFormatException e) {
                throw new BusinessException("config.weightInteger");
            }
        }
        if (total != 100) {
            throw new BusinessException("config.weightSum", total);
        }

        for (Map.Entry<String, String> entry : payload.entrySet()) {
            if (!DEFAULTS.containsKey(entry.getKey()) || entry.getValue() == null) {
                continue;
            }
            SysConfig config = configMapper.selectById(entry.getKey());
            if (config == null) {
                config = new SysConfig();
                config.setConfigKey(entry.getKey());
                config.setConfigValue(entry.getValue().trim());
                config.setUpdateTime(LocalDateTime.now());
                configMapper.insert(config);
            } else {
                config.setConfigValue(entry.getValue().trim());
                config.setUpdateTime(LocalDateTime.now());
                configMapper.updateById(config);
            }
        }
        return all();
    }

    /** 匹配算法使用的五维权重，顺序：距离 / 技能 / 评价 / 完成率 / 空闲 */
    public double[] weights() {
        Map<String, String> config = all();
        return new double[]{
                number(config, "weightDistance", 35),
                number(config, "weightSkill", 30),
                number(config, "weightRating", 15),
                number(config, "weightCompleted", 10),
                number(config, "weightIdle", 10)
        };
    }

    /** 推荐分数阈值，低于该分数的候选人不返回 */
    public int matchThreshold() {
        return (int) number(all(), "matchThreshold", 60);
    }

    public boolean boolValue(String key) {
        return Boolean.parseBoolean(all().getOrDefault(key, DEFAULTS.getOrDefault(key, "false")));
    }

    private double number(Map<String, String> config, String key, double fallback) {
        try {
            return Double.parseDouble(config.getOrDefault(key, String.valueOf(fallback)));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    /** 供启动时检查表是否存在（无表时给出提示而不是直接 500） */
    public long count() {
        Long count = configMapper.selectCount(new LambdaQueryWrapper<>());
        return count == null ? 0 : count;
    }
}
