// 中文语言包入口：自动合并 modules 下所有模块的 zhCN 片段
const modules = import.meta.glob('../modules/*.ts', { eager: true }) as Record<
  string,
  { default?: { zhCN?: Record<string, any> } }
>

const messages: Record<string, any> = {}
for (const mod of Object.values(modules)) {
  Object.assign(messages, mod.default?.zhCN ?? {})
}

export default messages
