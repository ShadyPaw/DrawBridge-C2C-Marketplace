export const PUBLIC_CREDIT_HINT = '公开信用等级仅反映历史公开表现，不等同于本次交易安全校验结果。'

export function resolveCreditLevel(score = 0) {
  const safeScore = Number.isFinite(Number(score)) ? Number(score) : 0
  if (safeScore >= 80) {
    return {
      level: 'Green',
      text: safeScore >= 90 ? 'Excellent' : 'Good',
      color: '#1f7a35',
      bgColor: '#edf9f0',
      borderColor: '#b7e4c1',
      dotColor: '#22c55e'
    }
  }
  if (safeScore >= 60) {
    return {
      level: 'Yellow',
      text: 'Medium',
      color: '#9a6700',
      bgColor: '#fff7e6',
      borderColor: '#f7d58a',
      dotColor: '#f59e0b'
    }
  }
  return {
    level: 'Red',
    text: 'Danger',
    color: '#c2412d',
    bgColor: '#fff0ed',
    borderColor: '#f2b8ae',
    dotColor: '#ef4444'
  }
}

export function getCreditBadgeClass(score = 0) {
  const level = resolveCreditLevel(score).level
  if (level === 'Green') return 'credit-badge--safe'
  if (level === 'Yellow') return 'credit-badge--medium'
  return 'credit-badge--danger'
}

export function resolveUserCreditLevel(score = 0) {
  const safeScore = Number.isFinite(Number(score)) ? Number(score) : 0

  if (safeScore >= 140) {
    return {
      text: '优秀',
      className: 'credit-badge--safe'
    }
  }

  if (safeScore >= 100) {
    return {
      text: '良好',
      className: 'credit-badge--safe'
    }
  }

  if (safeScore >= 60) {
    return {
      text: '中等',
      className: 'credit-badge--medium'
    }
  }

  return {
    text: '危险',
    className: 'credit-badge--danger'
  }
}