import axios from 'axios'

export interface Category { id: number; name: string; description?: string; sortOrder: number; status?: string }
export interface Activity { id: number; title: string; description?: string; organizerId?: number; organizerNickname?: string; categoryId: number; categoryName: string; startAt: string; endAt: string; signupDeadline: string; venueName: string; address: string; maxParticipants: number; currentParticipants: number; status?: string; reviewReason?: string; registrationStatus?: string }
export interface PageResult<T> { total: number; records: T[] }
export interface ApiResult<T> { code: number; msg: string | null; data: T }
export interface Profile { id: number; username: string; nickname?: string; avatarUrl?: string; roleCode: string; status: string }
export interface Registration { registrationId: number; activityId: number; activityTitle: string; categoryName: string; registrationStatus: string; registeredAt: string; registrationCanceledAt?: string; activityStatus: string; activityStartAt: string; activityEndAt: string; venueName: string; address: string; activityCanceledAt?: string }
export interface Participant { id: number; userId: number; nickname: string; avatarUrl?: string; registeredAt: string }

export const api = axios.create({ baseURL: '/api/v1', timeout: 12000 })
api.interceptors.request.use((config) => {
  const token = localStorage.getItem('activity-token')
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})
api.interceptors.response.use((response) => {
  const body = response.data as ApiResult<unknown>
  if (body && body.code === 0) return Promise.reject(new Error(body.msg || '请求失败'))
  return response
}, (error: unknown) => {
  if (axios.isAxiosError(error) && error.response?.status === 401) {
    localStorage.removeItem('activity-token')
    localStorage.removeItem('activity-role')
    window.dispatchEvent(new Event('activity-auth-expired'))
  }
  const message = axios.isAxiosError(error) ? (error.response?.data?.msg || error.message) : '请求失败'
  return Promise.reject(new Error(message))
})

async function request<T>(promise: Promise<{ data: ApiResult<T> }>): Promise<T> { return (await promise).data.data }
export const getCategories = () => request(api.get<ApiResult<Category[]>>('/categories'))
export const getActivities = (params: { keyword?: string; categoryId?: number; page: number; pageSize: number }) => request(api.get<ApiResult<PageResult<Activity>>>('/activities', { params }))
export const getActivity = (id: number) => request(api.get<ApiResult<Activity>>(`/activities/${id}`))
export const login = (username: string, password: string) => request(api.post<ApiResult<{ accessToken: string; roleCode: string; expiresIn: number }>>('/auth/login', { username, password }))
export const register = (username: string, password: string) => request(api.post<ApiResult<{ id: number; username: string; roleCode: string; status: string }>>('/auth/register', { username, password }))
export const getProfile = () => request(api.get<ApiResult<Profile>>('/users/me'))
export const updateProfile = (data: { nickname?: string; avatarUrl?: string }) => request(api.patch<ApiResult<Profile>>('/users/me', data))
export const getOrganized = () => request(api.get<ApiResult<Activity[]>>('/users/me/organized-activities'))
export const getRegistrations = () => request(api.get<ApiResult<Registration[]>>('/users/me/registrations'))
export const getParticipants = (id: number) => request(api.get<ApiResult<Participant[]>>(`/organizer/activities/${id}/registrations`))
export const createActivity = (payload: Record<string, unknown>) => request(api.post<ApiResult<Activity>>('/activities', payload))
export const updateActivity = (id: number, payload: Record<string, unknown>) => request(api.patch<ApiResult<Activity>>(`/activities/${id}`, payload))
export const resubmitActivity = (id: number) => request(api.post<ApiResult<Activity>>(`/activities/${id}/resubmit`))
export const activityAction = (id: number, action: 'cancel' | 'complete') => request(api.post<ApiResult<null>>(`/activities/${id}/${action}`))
export const registerActivity = (id: number) => request(api.post<ApiResult<unknown>>(`/activities/${id}/registrations`))
export const cancelRegistration = (id: number) => request(api.delete<ApiResult<null>>(`/activities/${id}/registrations/me`))
export const adminActivities = (status?: string) => request(api.get<ApiResult<Activity[]>>('/admin/activities', { params: status ? { status } : {} }))
export const reviewActivity = (id: number, action: 'approve' | 'reject' | 'cancel', reason?: string) => request(api.post<ApiResult<null>>(`/admin/activities/${id}/${action}`, action === 'reject' ? { reason } : undefined))
export const adminCategories = () => request(api.get<ApiResult<Category[]>>('/admin/categories'))
export const createCategory = (payload: Record<string, unknown>) => request(api.post<ApiResult<Category>>('/admin/categories', payload))
export const updateCategory = (id: number, payload: Record<string, unknown>) => request(api.patch<ApiResult<Category>>(`/admin/categories/${id}`, payload))
export const setCategoryStatus = (id: number, status: string) => request(api.patch<ApiResult<Category>>(`/admin/categories/${id}/status`, { status }))
export const adminUsers = () => request(api.get<ApiResult<Profile[]>>('/admin/users'))
export interface NotificationItem { id: number; type: string; title: string; content: string; relatedActivityId?: number; read: boolean; readAt?: string; createdAt: string }
export const setUserStatus = (id: number, status: string) => request(api.patch<ApiResult<Profile>>(`/admin/users/${id}/status`, { status }))
export const getNotifications = () => request(api.get<ApiResult<NotificationItem[]>>('/users/me/notifications'))
export const getUnreadNotificationCount = () => request(api.get<ApiResult<{ unreadCount: number }>>('/users/me/notifications/unread-count'))
export interface WaitlistItem { waitlistId: number; activityId: number; activityTitle: string; activityStartAt: string; activityStatus: string; waitlistStatus: string; position?: number; createdAt: string; promotedAt?: string }
export const markNotificationRead = (id: number) => request(api.patch<ApiResult<null>>(`/notifications/${id}/read`))
export const joinWaitlist = (activityId: number) => request(api.post<ApiResult<WaitlistItem>>(`/activities/${activityId}/waitlist`))
export const cancelWaitlist = (activityId: number) => request(api.delete<ApiResult<null>>(`/activities/${activityId}/waitlist/me`))
export const getMyWaitlist = () => request(api.get<ApiResult<WaitlistItem[]>>('/users/me/waitlist'))
