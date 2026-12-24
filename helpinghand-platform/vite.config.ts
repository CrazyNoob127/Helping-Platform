import { fileURLToPath, URL } from 'node:url'
import { defineConfig, loadEnv } from 'vite'
import vue from '@vitejs/plugin-vue'

/**
 * 端口对照（原端口被占用后的新映射）
 * ┌───────────────┬──────────┬──────────┬─────────────────────────────┐
 * │ 服务          │ 原端口   │ 新端口   │ 覆盖方式                    │
 * ├───────────────┼──────────┼──────────┼─────────────────────────────┤
 * │ Spring Boot   │ 8080     │ 8081     │ SERVER_PORT / --server.port │
 * │ Vite 开发服务 │ 5173     │ 5174     │ VITE_DEV_PORT               │
 * └───────────────┴──────────┴──────────┴─────────────────────────────┘
 * 前端业务代码始终请求 /api（VITE_API_BASE_URL=/api），由下面的代理转发到后端，
 * 因此换端口只需改 .env 与 proxy.target，无需改任何 api/*.ts。
 */
export default defineConfig(({ mode }) => {
  // 读取 .env / .env.[mode]（第三个参数传 '' 表示读取全部变量，含非 VITE_ 前缀）
  const env = loadEnv(mode, process.cwd(), '')

  // 前端开发端口：默认 5174（原 5173 已被其他 Vite 实例占用）
  const devPort = Number(env.VITE_DEV_PORT || 5174)

  // 代理目标：默认指向新的后端端口 8081（原 8080 被 CustomerService 服务占用）
  // 如果后端改用备选端口（如 8090），只需在 .env.development 里改 VITE_PROXY_TARGET
  const proxyTarget = env.VITE_PROXY_TARGET || 'http://localhost:8081'

  return {
    plugins: [vue()],
    resolve: {
      // 统一 @ = src，i18n / 语言包 / 组件之间用别名引用，避免深层相对路径
      alias: { '@': fileURLToPath(new URL('./src', import.meta.url)) }
    },
    server: {
      host: '0.0.0.0',
      port: devPort,
      // 端口被占用时自动顺延到下一个可用端口（5174 → 5175），避免启动直接失败
      strictPort: false,
      proxy: {
        // 开发环境把 /api 转发到 Spring Boot，避免跨域；接口前缀保持不变
        '/api': {
          target: proxyTarget,
          changeOrigin: true,
          // 客服 SSE 流式与 FunASR 冷启动（约 160s）可能长时间无响应，关闭代理自身超时
          timeout: 0,
          proxyTimeout: 0
        }
      }
    },
    // `npm run preview` 预览构建产物用的端口（原 4173，顺延一档避免与其它预览冲突）
    preview: {
      port: Number(env.VITE_PREVIEW_PORT || 4174),
      strictPort: false
    }
  }
})
