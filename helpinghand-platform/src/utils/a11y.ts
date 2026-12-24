/**
 * 无障碍工具集（搭把手平台）
 * 1) 图标 SVG 兜底：统一补 focusable="false" / aria-hidden="true"（纯装饰图标不进读屏焦点）
 * 2) 表单校验状态映射：把 Element Plus 的 is-error 转成 aria-invalid / aria-describedby
 * 3) prefers-reduced-motion 查询（供 JS 侧动效降级）
 */

/** 判断一个 svg 是否"有语义"：带 role="img"、aria-label 或 <title> 时保留可访问性 */
function isMeaningfulSvg(svg: SVGSVGElement): boolean {
  if (svg.getAttribute('role') === 'img') return true
  if (svg.hasAttribute('aria-label') || svg.hasAttribute('aria-labelledby')) return true
  if (svg.querySelector('title')) return true
  return false
}

function patchSvg(root: ParentNode) {
  const list = root.querySelectorAll('svg')
  list.forEach((node) => {
    const svg = node as SVGSVGElement
    if (!svg.hasAttribute('focusable')) svg.setAttribute('focusable', 'false')
    if (!isMeaningfulSvg(svg) && !svg.hasAttribute('aria-hidden')) {
      svg.setAttribute('aria-hidden', 'true')
    }
  })
}

/**
 * 全局图标 A11y 兜底（在 app.mount 后调用一次）。
 * Element Plus 图标最终渲染为 <svg>，默认没有 focusable / aria-hidden，
 * 在 Windows 高对比与部分读屏下会被当作可聚焦图形读出，这里统一修正。
 */
export function initDecorativeSvg(scope: ParentNode = document.body): void {
  if (typeof document === 'undefined') return
  patchSvg(scope)
  const observer = new MutationObserver((records) => {
    records.forEach((record) => {
      record.addedNodes.forEach((added) => {
        if (added.nodeType !== 1) return
        const el = added as Element
        if (el.tagName.toLowerCase() === 'svg') {
          const svg = el as unknown as SVGSVGElement
          if (!svg.hasAttribute('focusable')) svg.setAttribute('focusable', 'false')
          if (!isMeaningfulSvg(svg) && !svg.hasAttribute('aria-hidden')) {
            svg.setAttribute('aria-hidden', 'true')
          }
          return
        }
        patchSvg(el)
      })
    })
  })
  observer.observe(document.body, { childList: true, subtree: true })
}

/** 用户是否开启了"减少动态效果"（系统设置或页面语言偏好） */
export function prefersReducedMotion(): boolean {
  if (typeof window === 'undefined' || typeof window.matchMedia !== 'function') return false
  return window.matchMedia('(prefers-reduced-motion: reduce)').matches
}

/**
 * 把 Element Plus 表单的校验结果同步到无障碍属性：
 * - 出错控件 aria-invalid="true"，并通过 aria-describedby 关联错误文本
 * - 返回第一个出错控件（可直接 focus，便于“错误汇总可聚焦”）
 */
export function syncFormItemErrors(root: HTMLElement | null | undefined): HTMLElement | null {
  if (!root) return null
  const items = Array.from(root.querySelectorAll<HTMLElement>('.el-form-item'))
  let firstInvalid: HTMLElement | null = null

  items.forEach((item, itemIndex) => {
    const control = item.querySelector<HTMLElement>('input, textarea, .el-select__wrapper')
    const errorBox = item.querySelector<HTMLElement>('.el-form-item__error')
    if (!control) return

    if (errorBox && item.classList.contains('is-error')) {
      if (!errorBox.id) errorBox.id = `form-error-${itemIndex}-${Math.random().toString(36).slice(2, 7)}`
      const described = new Set((control.getAttribute('aria-describedby') || '').split(' ').filter(Boolean))
      described.add(errorBox.id)
      control.setAttribute('aria-describedby', Array.from(described).join(' '))
      control.setAttribute('aria-invalid', 'true')
      errorBox.setAttribute('role', 'alert')
      if (!firstInvalid) firstInvalid = control
    } else {
      control.removeAttribute('aria-invalid')
    }
  })

  return firstInvalid
}

/** 校验通过/重置后清理错误标记 */
export function resetFormItemErrors(root: HTMLElement | null | undefined): void {
  if (!root) return
  root.querySelectorAll<HTMLElement>('input, textarea, .el-select__wrapper').forEach((control) => {
    control.removeAttribute('aria-invalid')
    control.removeAttribute('aria-describedby')
  })
}
