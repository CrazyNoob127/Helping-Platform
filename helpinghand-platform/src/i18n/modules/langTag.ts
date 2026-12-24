/** 沟通语言标签（用户自由填写）：输入组件、列表展示、校验提示共用文案 */
export default {
  zhCN: {
    langTag: {
      label: '沟通语言',
      placeholder: '输入语言后回车添加，如：中文、英语、粤语',
      inputAria: '输入沟通语言标签，回车或逗号添加',
      groupAria: '已添加的沟通语言标签',
      addAria: '添加语言标签：{tag}',
      removeAria: '移除语言标签：{tag}',
      hint: '选填，最多 {max} 个，每个不超过 {len} 个字符；不填则显示「未指定」',
      limit: '最多添加 {max} 个语言标签',
      tooLong: '单个语言标签不能超过 {len} 个字符',
      illegal: '语言标签不能包含 < > " \' ; , 等特殊字符',
      duplicate: '该语言标签已添加',
      added: '已添加语言标签：{tag}',
      removed: '已移除语言标签：{tag}',
      notSpecified: '未指定',
      originalNote: '原文',
      suggestionsLabel: '常用语言',
      suggestions: ['中文', '英语', '粤语', '四川话', '中英双语', '手语']
    }
  },
  enUS: {
    langTag: {
      label: 'Communication languages',
      placeholder: 'Type a language, press Enter to add (e.g. Chinese, English, Cantonese)',
      inputAria: 'Enter a communication language tag, press Enter or comma to add',
      groupAria: 'Added communication language tags',
      addAria: 'Add language tag: {tag}',
      removeAria: 'Remove language tag: {tag}',
      hint: 'Optional — up to {max} tags, {len} characters each; empty shows “Not specified”',
      limit: 'You can add up to {max} language tags',
      tooLong: 'Each language tag can be at most {len} characters',
      illegal: 'Language tags cannot contain < > " \' ; , and similar special characters',
      duplicate: 'That language tag is already added',
      added: 'Language tag added: {tag}',
      removed: 'Language tag removed: {tag}',
      notSpecified: 'Not specified',
      originalNote: 'original',
      suggestionsLabel: 'Common',
      suggestions: ['Chinese', 'English', 'Cantonese', 'Sichuanese', 'Bilingual', 'Sign language']
    }
  }
}