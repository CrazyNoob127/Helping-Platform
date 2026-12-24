// English (en-US) message bundle entry: merges every enUS fragment under ../modules
const modules = import.meta.glob('../modules/*.ts', { eager: true }) as Record<
  string,
  { default?: { enUS?: Record<string, any> } }
>

const messages: Record<string, any> = {}
for (const mod of Object.values(modules)) {
  Object.assign(messages, mod.default?.enUS ?? {})
}

export default messages
