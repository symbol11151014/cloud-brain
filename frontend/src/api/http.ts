import axios from 'axios'

// 认证实现由公共模块统一添加，模块内不重复创建实例。
export const http = axios.create({ baseURL: '/api/v1', timeout: 60000 })
