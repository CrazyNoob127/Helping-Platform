import type { Component } from 'vue'

/** 统计卡片数据结构：页面通过 computed 汇总后传给 StatisticCard */
export interface StatItem {
  label: string
  value: string | number
  icon?: Component
  color: string
  bg: string
  suffix?: string
  change?: string
  hint?: string
}
