import { createBrowserRouter } from 'react-router-dom'
import { ForgotPasswordPage, LoginPage, ResetPasswordPage, SignUpPage } from '@/features/auth'
import { HomePage } from '@/features/meeting'
import { CoursePage, CoursesPage, JoinCoursePage } from '@/features/course'
import { AppLayout } from '@/shared/layout/AppLayout'
import { DashboardPage } from '@/features/analytics'
import { ProfilePage } from '@/features/user'
import { NotFoundPage } from './NotFoundPage'

export const router = createBrowserRouter([{
  element: <AppLayout />,
  children: [
  { path: '/', element: <HomePage /> },
  { path: '/login', element: <LoginPage /> },
  { path: '/signup', element: <SignUpPage /> },
  { path: '/forgot-password', element: <ForgotPasswordPage /> },
  { path: '/reset-password', element: <ResetPasswordPage /> },
  { path: '/courses', element: <CoursesPage /> },
  { path: '/courses/:courseId', element: <CoursePage /> },
  { path: '/join-course/:code', element: <JoinCoursePage /> },
  { path: '/courses/:courseId/dashboard', element: <DashboardPage /> },
  { path: '/profile', element: <ProfilePage /> },
  { path: '/join/:publicId', lazy: () => import('@/features/room/pages/JoinLinkPage').then((m) => ({ Component: m.JoinLinkPage })) },
  { path: '/prejoin', lazy: () => import('@/features/room/pages/PreJoinLobby').then((m) => ({ Component: m.PreJoinLobby })) },
  { path: '/waiting/:meetingId', lazy: () => import('@/features/room/pages/WaitingRoomPage').then((m) => ({ Component: m.WaitingRoomPage })) },
  { path: '/room/:meetingId', lazy: () => import('@/features/room/pages/MeetingRoomPage').then((m) => ({ Component: m.MeetingRoomPage })) },
  { path: '*', element: <NotFoundPage /> },
]},
])
