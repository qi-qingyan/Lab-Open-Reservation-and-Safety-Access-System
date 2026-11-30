import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'
import StatusTag from './StatusTag.vue'

// el-tag 在本测试中用一个轻量桩替代，避免引入完整 Element Plus
const stubs = {
  'el-tag': {
    props: ['type'],
    template: '<span class="stub-tag" :data-type="type"><slot /></span>'
  }
}

describe('StatusTag 组件', () => {
  it('渲染待审批状态与 warning 类型', () => {
    const wrapper = mount(StatusTag, { props: { status: 'PENDING' }, global: { stubs } })
    expect(wrapper.text()).toBe('待审批')
    expect(wrapper.find('.stub-tag').attributes('data-type')).toBe('warning')
  })

  it('渲染已通过与 success 类型', () => {
    const wrapper = mount(StatusTag, { props: { status: 'APPROVED' }, global: { stubs } })
    expect(wrapper.text()).toBe('已通过')
    expect(wrapper.find('.stub-tag').attributes('data-type')).toBe('success')
  })

  it('未知状态回退为原文与 info', () => {
    const wrapper = mount(StatusTag, { props: { status: 'WHATEVER' }, global: { stubs } })
    expect(wrapper.text()).toBe('WHATEVER')
    expect(wrapper.find('.stub-tag').attributes('data-type')).toBe('info')
  })

  it('状态变化后重新渲染', async () => {
    const wrapper = mount(StatusTag, { props: { status: 'PENDING' }, global: { stubs } })
    await wrapper.setProps({ status: 'MISSED' })
    expect(wrapper.text()).toBe('爽约')
    expect(wrapper.find('.stub-tag').attributes('data-type')).toBe('danger')
  })
})