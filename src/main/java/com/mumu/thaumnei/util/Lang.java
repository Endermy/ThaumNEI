package com.mumu.thaumnei.util;

import net.minecraft.client.resources.I18n;

public final class Lang {

    private Lang() {}

    /** 取本地化文本；没有对应语言文件时退回中文原文 */
    public static String get(String key, String fallback) {
        try {
            String value = I18n.format(key);
            if (value != null && !value.isEmpty() && !key.equals(value)) return value;
        } catch (Throwable ignored) {
            // I18n 在极早期可能不可用
        }
        return fallback;
    }
}
