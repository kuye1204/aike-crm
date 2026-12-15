<template>
 <div class="crm-shell" :class="{'nav-open':navOpen}">
  <button v-if="navOpen" class="nav-scrim" aria-label="关闭导航" @click="navOpen=false"/>
  <aside class="crm-sidebar">
   <router-link to="/dashboard" class="brand"><span class="brand-mark">a<span> /</span></span><span><strong>艾氪 CRM</strong><small>设计业务管理</small></span></router-link>
   <div class="studio-label"><span class="studio-dot"/>我的设计工作室</div>
   <nav aria-label="主导航"><section v-for="group in groups" :key="group.label" class="nav-group"><div class="nav-label">{{group.label}}</div><router-link v-for="item in group.items" :key="item.path" :to="item.path" class="nav-link" :class="{active:route.path===item.path}" :aria-current="route.path===item.path?'page':undefined" @click="navOpen=false"><UiIcon :name="item.icon"/><span>{{item.label}}</span><span v-if="route.path===item.path" class="nav-active-dot"/></router-link></section></nav>
   <div class="sidebar-foot"><span class="avatar">艾</span><div><strong>艾氪设计工作室</strong><small>让每一次交付都有记录</small></div></div>
  </aside>
  <div class="crm-workspace">
   <header class="crm-topbar"><div class="breadcrumb"><button class="nav-toggle" aria-label="展开导航" @click="navOpen=!navOpen"><UiIcon name="menu"/></button><span>工作空间</span><span class="crumb-slash">/</span><strong>{{title}}</strong></div><div class="topbar-right"><span class="topbar-date">{{today}}</span><span class="topbar-avatar" aria-label="艾氪工作室">艾</span></div></header>
   <main class="crm-main"><router-view/></main>
  </div>
 </div>
</template>
<script setup>
import {computed,ref} from 'vue'
import {useRoute} from 'vue-router'
import UiIcon from '../components/UiIcon.vue'
import { getUserInfo } from '../utils/auth'
const route=useRoute(),navOpen=ref(false)
const isAdmin=getUserInfo()?.role==='ADMIN'
const groups=[{label:'日常工作',items:[{path:'/dashboard',label:'工作台',icon:'grid'},{path:'/delivery',label:'设计交付',icon:'layers'},{path:'/projects',label:'项目管理',icon:'folder'},{path:'/customers',label:'客户管理',icon:'users'}]},{label:'海外业务',items:[{path:'/b2b-customers',label:'海外 B2B 客户',icon:'users'},{path:'/gmail',label:'Gmail 连接',icon:'message'},{path:'/gmail-review',label:'邮件审核',icon:'message'}]},{label:'业务往来',items:[{path:'/quotations',label:'报价管理',icon:'file'},{path:'/payments',label:'收款管理',icon:'wallet'},{path:'/follow-records',label:'跟进记录',icon:'message'}]},{label:'产品与样品',items:[{path:'/products',label:'产品资料',icon:'box'},{path:'/samples',label:'打样跟踪',icon:'sample'}]},...(isAdmin?[{label:'系统',items:[{path:'/users',label:'用户管理',icon:'users'}]}]:[])]
const title=computed(()=>groups.flatMap(g=>g.items).find(i=>i.path===route.path)?.label||'工作空间')
const today=new Intl.DateTimeFormat('zh-CN',{month:'long',day:'numeric',weekday:'long'}).format(new Date())
</script>
