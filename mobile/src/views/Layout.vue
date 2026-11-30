<template>
  <div class="page">
    <van-nav-bar :title="title" fixed placeholder safe-area-inset-top />
    <div class="page-body">
      <router-view />
    </div>
    <van-tabbar route fixed safe-area-inset-bottom>
      <van-tabbar-item replace to="/home" icon="apps-o">实验室</van-tabbar-item>
      <van-tabbar-item replace to="/mine" icon="todo-list-o">我的预约</van-tabbar-item>
      <van-tabbar-item replace to="/permits" icon="qr">准入凭证</van-tabbar-item>
      <van-tabbar-item replace to="/profile" icon="user-o">我的</van-tabbar-item>
    </van-tabbar>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()
const title = computed(() => route.meta.title || '实验室预约')
</script>