import { createRouter, createWebHistory } from 'vue-router'

import Layout from '../views/Layout.vue'
import Dashboard from '../views/dashboard/Dashboard.vue'
import CustomerList from '../views/customer/CustomerList.vue'
import ProjectList from '../views/project/ProjectList.vue'
import QuotationList from '../views/quotation/QuotationList.vue'
import PaymentList from '../views/payment/PaymentList.vue'
import FollowRecordList from '../views/followRecord/FollowRecordList.vue'
import B2bCustomerList from '../views/b2b/B2bCustomerList.vue'
import GmailConnect from '../views/gmail/GmailConnect.vue'
import GmailReview from '../views/gmail/GmailReview.vue'
import Login from '../views/Login.vue'
import DeliveryBoard from '../views/delivery/DeliveryBoard.vue'
import ProductList from '../views/manufacturing/ProductList.vue'
import SampleList from '../views/manufacturing/SampleList.vue'
import UserList from '../views/users/UserList.vue'

const routes = [
  {
    path: '/login',
    name: 'Login',
    component: Login
  },
  {
    path: '/',
    component: Layout,
    redirect: '/dashboard',
    children: [
      { path: 'delivery', name: 'Delivery', component: DeliveryBoard },
      { path: 'products', name: 'Products', component: ProductList },
      { path: 'samples', name: 'Samples', component: SampleList },
      {
        path: 'dashboard',
        name: 'Dashboard',
        component: Dashboard
      },
      {
        path: 'customers',
        name: 'Customers',
        component: CustomerList
      },
      {
        path: 'follow-records',
        name: 'FollowRecords',
        component: FollowRecordList
      },
      {
        path: 'b2b-customers',
        name: 'B2bCustomers',
        component: B2bCustomerList
      },
      {
        path: 'gmail',
        name: 'GmailConnect',
        component: GmailConnect
      },
      {
        path: 'gmail-review',
        name: 'GmailReview',
        component: GmailReview
      },
      {
        path: 'projects',
        name: 'Projects',
        component: ProjectList
      },
      {
        path: 'quotations',
        name: 'Quotations',
        component: QuotationList
      },
      {
        path: 'payments',
        name: 'Payments',
        component: PaymentList
      },
      {
        path: 'users',
        name: 'Users',
        component: UserList
      }
    ]
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

// 登录拦截：Vue Router 4 推荐 return，不用 next()
router.beforeEach((to, from) => {
  const token = localStorage.getItem('token')

  // 登录页直接放行
  if (to.path === '/login') {
    return true
  }

  // 没有 token，跳转登录页
  if (!token) {
    return '/login'
  }

  // 有 token，正常访问
  return true
})

export default router