import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import 'element-plus/dist/index.css'
import App from './App.vue'
import router from './router'
import i18n from './i18n'
import './assets/styles/reset.scss'
import './assets/styles/tokens.scss'
import './assets/styles/global.scss'
import './assets/styles/collage.scss'
// 无障碍增强层（必须在设计系统之后引入，才能覆盖焦点态与强制色规则）
import './assets/styles/a11y.scss'
// 国际化视觉适配（字体栈 / 英文长文案）——放在最后，仅覆盖字体相关变量
import './assets/styles/i18n.scss'
import { initDecorativeSvg } from './utils/a11y'

// Element Plus 的语言包由 App.vue 的 <el-config-provider :locale> 响应式注入，
// 这里不再硬编码 zhCn，避免切换语言后分页器、日期选择器仍是中文。
const app = createApp(App)
app.use(createPinia()).use(router).use(i18n).use(ElementPlus).mount('#app')

// 图标 SVG 兜底：补 focusable="false" / aria-hidden="true"，避免装饰图标进入读屏与 Tab 序列
initDecorativeSvg()
