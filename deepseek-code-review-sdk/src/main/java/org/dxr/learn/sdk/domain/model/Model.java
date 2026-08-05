package org.dxr.learn.sdk.domain.model;

import com.fasterxml.jackson.annotation.JsonAnyGetter;

import lombok.Data;
import lombok.Getter;
import lombok.Setter;

/**
 * DeepSeek 模型枚举，定义可用的模型及其说明
 *
 * @author 董徐荣 <xurong.dong@ctg.cn>
 * Created on 2026-08-05
 */
@Getter
public enum Model {
    /** 新一代 DeepSeek 模型，适合快速任务！ */
    DEEPSEEK_V4_FLASH("deepseek-v4-flash","新一代deepseek模型，适合快速任务！"),
    /** 新一代 DeepSeek 模型，适合复杂任务！ */
    DEEPSEEK_V4_PRO("deepseek-v4-pro","新一代deepseek模型，适合复杂任务！");
    /** 模型名称，用于 API 调用时指定模型 */
    private final String model;
    /** 模型描述 */
    private final String description;

    Model(String model, String description) {
        this.model = model;
        this.description = description;
    }
}
