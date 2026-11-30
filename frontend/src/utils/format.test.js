import { describe, expect, it } from 'vitest'
import {
  faultText, minutesText, riskText, riskType, roleText,
  statusText, statusType, validateSlot
} from './format'

describe('预约状态映射', () => {
  it('已知状态返回中文与标签类型', () => {
    expect(statusText('PENDING')).toBe('待审批')
    expect(statusText('APPROVED')).toBe('已通过')
    expect(statusText('MISSED')).toBe('爽约')
    expect(statusType('PENDING')).toBe('warning')
    expect(statusType('APPROVED')).toBe('success')
    expect(statusType('MISSED')).toBe('danger')
  })

  it('未知状态原样返回、类型兜底为 info', () => {
    expect(statusText('UNKNOWN')).toBe('UNKNOWN')
    expect(statusType('UNKNOWN')).toBe('info')
    expect(statusText(undefined)).toBe('')
  })
})

describe('风险等级与角色', () => {
  it('风险等级中文', () => {
    expect(riskText(1)).toBe('普通')
    expect(riskText(3)).toBe('高危')
    expect(riskType(3)).toBe('danger')
  })

  it('角色中文', () => {
    expect(roleText('STUDENT')).toBe('学生')
    expect(roleText('DEPT')).toBe('院系管理员')
    expect(roleText('')).toBe('')
  })
})

describe('故障状态', () => {
  it('映射中文', () => {
    expect(faultText('OPEN')).toBe('待处理')
    expect(faultText('FIXED')).toBe('已修复')
  })
})

describe('机时格式化', () => {
  it('进行中与分钟/小时', () => {
    expect(minutesText(null)).toBe('进行中')
    expect(minutesText(45)).toBe('45 分钟')
    expect(minutesText(135)).toBe('2 小时 15 分钟')
    expect(minutesText('abc')).toBe('-')
  })
})

describe('预约时段校验', () => {
  it('缺少时间', () => {
    expect(validateSlot('', '10:00')).toBe('请选择开始与结束时间')
  })
  it('开始不早于结束', () => {
    expect(validateSlot('10:00', '10:00')).toBe('开始时间必须早于结束时间')
    expect(validateSlot('11:00', '10:00')).toBe('开始时间必须早于结束时间')
  })
  it('少于 30 分钟', () => {
    expect(validateSlot('10:00', '10:20')).toBe('单次预约至少 30 分钟')
  })
  it('合法时段返回 null', () => {
    expect(validateSlot('10:00', '10:30')).toBeNull()
    expect(validateSlot('08:00', '22:00')).toBeNull()
  })
})