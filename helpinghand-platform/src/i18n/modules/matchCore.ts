/** 首页一键智能匹配舞台（MatchCore）——含飘动纸条、雷达等价文本与计时播报 */
export default {
  zhCN: {
    matchCore: {
      title: '一键智能匹配',
      pool: [
        { label: '代取快递', dist: '120m', lang: '中文' },
        { label: '修水龙头', dist: '80m', urgent: true, lang: '中文' },
        { label: '代遛狗', dist: '260m', lang: '英语' },
        { label: '代取药', dist: '150m', lang: '粤语' },
        { label: '帮忙搬家', dist: '340m', lang: '中文' },
        { label: '取文件', dist: '210m', lang: '英语' },
        { label: '代买早餐', dist: '95m', lang: '中文' },
        { label: '电脑维修', dist: '180m', lang: '双语' },
        { label: '陪诊取药', dist: '300m', lang: '手语' }
      ],
      radarNodes: [
        '搜索半径：100 米、300 米、1 千米三圈',
        '附近 80m 王师傅，可立即响应',
        '附近 120m 林同学，可立即响应',
        '附近 260m 陈阿姨，已接单'
      ],
      radarInfoPrefix: '雷达可视信息：',
      slipExplain: '匹配过程中会飘出示意任务纸条，示例：',
      slipItem: '{label}，距离 {dist}，语言 {lang}',
      slipUrgent: '，紧急任务',
      urgentTag: '紧急',
      announceStart: '开始智能匹配：正在按任务地点与沟通语言，优先汇聚可中文、英语沟通的附近邻居。匹配中可随时按「停止匹配」。',
      announceMidpoint: '匹配进行中，已用时 3 秒，已发现 {n} 位附近邻居。',
      announceStop: '已停止匹配。共发现 {n} 位附近邻居，可查看匹配结果。',
      announceFinish: '匹配完成：80 米内有邻居可响应，已发现 12 位附近邻居。',
      announceReset: '已重置，可以重新开始智能匹配。',
      hintMatching: '已发现附近 {n} 位可响应邻居…',
      hintStopped: '已停止 · 已发现 {n} 位附近邻居',
      hintDone: '匹配完成 · 80m 内有邻居可响应',
      hintIdle: '根据任务地点与沟通语言匹配最近邻居',
      btnStopAria: '停止智能匹配，当前状态：匹配中',
      btnRestartAriaStopped: '重新开始智能匹配，当前状态：已停止',
      btnRestartAriaDone: '重新开始智能匹配，当前状态：匹配完成',
      btnStartAria: '一键智能匹配，当前状态：待开始',
      labelMatching: '匹配中',
      labelDone: '匹配完成',
      labelIdle: '一键智能匹配',
      stop: '停止匹配',
      viewResults: '查看匹配结果',
      again: '再匹配一次'
    }
  },
  enUS: {
    matchCore: {
      title: 'One-tap smart match',
      pool: [
        { label: 'Parcel pickup', dist: '120m', lang: 'ZH' },
        { label: 'Fix a tap', dist: '80m', urgent: true, lang: 'ZH' },
        { label: 'Dog walk', dist: '260m', lang: 'EN' },
        { label: 'Pharmacy run', dist: '150m', lang: 'Yue' },
        { label: 'Moving help', dist: '340m', lang: 'ZH' },
        { label: 'Fetch documents', dist: '210m', lang: 'EN' },
        { label: 'Buy breakfast', dist: '95m', lang: 'ZH' },
        { label: 'PC repair', dist: '180m', lang: 'Bilingual' },
        { label: 'Clinic escort', dist: '300m', lang: 'Sign' }
      ],
      radarNodes: [
        'Search rings: 100 m, 300 m and 1 km',
        'Mr. Wang, 80m away, available now',
        'Lin, 120m away, available now',
        'Aunt Chen, 260m away, already on a job'
      ],
      radarInfoPrefix: 'Radar equivalent: ',
      slipExplain: 'Task slips drift by during matching, for example:',
      slipItem: '{label}, {dist} away, language {lang}',
      slipUrgent: ', urgent task',
      urgentTag: 'Urgent',
      announceStart: 'Smart match started: gathering nearby neighbors by task location and language, prioritizing Chinese and English speakers. Press Stop matching any time.',
      announceMidpoint: 'Matching in progress, 3 seconds elapsed, {n} neighbors found so far.',
      announceStop: 'Matching stopped. {n} neighbors found. You can review the results.',
      announceFinish: 'Match complete: neighbors available within 80 m, 12 neighbors found.',
      announceReset: 'Reset. You can start the smart match again.',
      hintMatching: '{n} responsive neighbors found…',
      hintStopped: 'Stopped · {n} neighbors found',
      hintDone: 'Matched · a neighbor can respond within 80m',
      hintIdle: 'Match nearest neighbors by task location and language',
      btnStopAria: 'Stop smart match, current state: matching',
      btnRestartAriaStopped: 'Start smart match again, current state: stopped',
      btnRestartAriaDone: 'Start smart match again, current state: matched',
      btnStartAria: 'One-tap smart match, current state: ready',
      labelMatching: 'Matching',
      labelDone: 'Matched',
      labelIdle: 'One-tap match',
      stop: 'Stop matching',
      viewResults: 'See results',
      again: 'Match again'
    }
  }
}
