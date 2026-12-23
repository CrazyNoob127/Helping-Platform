import type { Component } from 'vue'
import {
  User, List, Connection, TrendCharts, House, ShoppingCart, Tools,
  Reading, Sunrise, MoreFilled, Tickets, CircleCheck, Loading, Money,
  ChatDotRound, Bell, Star, Medal, Location, Clock, Promotion, Setting
} from '@element-plus/icons-vue'

/** 统一图标注册表：mock 数据中的 icon 字段通过 resolveIcon 转成组件 */
export const iconMap: Record<string, Component> = {
  User,
  List,
  Connection,
  TrendCharts,
  House,
  ShoppingCart,
  Tools,
  Reading,
  Sunrise,
  MoreFilled,
  Tickets,
  CircleCheck,
  Loading,
  Money,
  ChatDotRound,
  Bell,
  Star,
  Medal,
  Location,
  Clock,
  Promotion,
  Setting
}

export function resolveIcon(name?: string): Component {
  if (!name) return TrendCharts
  return iconMap[name] ?? TrendCharts
}
