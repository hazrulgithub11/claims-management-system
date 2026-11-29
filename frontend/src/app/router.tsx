import { createBrowserRouter } from 'react-router'
import { PlaceholderHomePage } from '@/app/PlaceholderHomePage'

export const router = createBrowserRouter([
  {
    path: '/',
    element: <PlaceholderHomePage />,
  },
])
