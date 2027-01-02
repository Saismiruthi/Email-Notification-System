import {
  AppShell,
  Avatar,
  Box,
  Burger,
  Button,
  Divider,
  Group,
  Menu,
  NavLink,
  Stack,
  Text,
  Title,
} from '@mantine/core'
import { useDisclosure } from '@mantine/hooks'
import {
  Activity,
  FileText,
  History,
  LayoutDashboard,
  LogOut,
  MailPlus,
  Settings,
  Sparkles,
  ShieldAlert,
  UserRound,
} from 'lucide-react'
import { useQueryClient } from '@tanstack/react-query'
import { Outlet, useLocation, useNavigate } from 'react-router-dom'
import { useAuth } from '../auth/useAuth'

const navigation = [
  { label: 'Dashboard', path: '/dashboard', icon: LayoutDashboard },
  { label: 'Templates', path: '/templates', icon: FileText },
  { label: 'Send Email', path: '/send-email', icon: MailPlus },
  { label: 'Email History', path: '/history', icon: History },
  { label: 'Mail Assistant', path: '/assistant', icon: Sparkles },
]

export function AppShellLayout() {
  const [opened, { toggle, close }] = useDisclosure()
  const { user, logout } = useAuth()
  const queryClient = useQueryClient()
  const location = useLocation()
  const navigate = useNavigate()

    const handleLogout = async () => {
        try {
            await logout()
        } finally {
            queryClient.clear()
            await navigate('/login', { replace: true })
        }
    }

  const renderNav = (label: string, path: string, Icon: typeof LayoutDashboard) => (
    <NavLink
      key={path}
      label={label}
      leftSection={<Icon size={18} />}
      active={location.pathname === path}
      onClick={() => {
          void navigate(path)
          close()
      }}
      styles={{
        root: {
          color: '#C8D1E4',
          borderRadius: 8,
          marginBottom: 4,
        },
      }}
    />
  )

  return (
    <AppShell
      padding={{ base: 'sm', sm: 'md', lg: 'lg' }}
      header={{ height: 72 }}
      navbar={{ width: 264, breakpoint: 'sm', collapsed: { mobile: !opened } }}
      styles={{
        main: { background: '#F5F7FA' },
        header: { borderBottom: '1px solid #E4E7EC' },
      }}
    >
      <AppShell.Header>
        <Group h="100%" px={{ base: 'sm', sm: 'md', lg: 'lg' }} justify="space-between" wrap="nowrap">
          <Group>
            <Burger opened={opened} onClick={toggle} hiddenFrom="sm" size="sm" />
            <Box style={{ minWidth: 0 }}>
              <Text fw={700} size="sm" c="#1F2937">
                Growfin Email Operations
              </Text>
              <Text size="xs" c="dimmed">
                Transactional email control center
              </Text>
            </Box>
          </Group>
          <Group>
            <Box visibleFrom="sm">
              <Text size="sm" fw={600} ta="right">
                {user?.email}
              </Text>
              <Text size="xs" c="dimmed" ta="right">
                {user?.role}
              </Text>
            </Box>
              <Menu
                  shadow="md"
                  width={280}
                  position="bottom-end"
                  withArrow
                  withinPortal={false}
                  transitionProps={{ duration: 0 }}
              >
                  <Menu.Target>
                <Avatar
                  color="teal"
                  radius="xl"
                  style={{ cursor: 'pointer' }}
                  aria-label="Open profile menu"
                  role="button"
                  tabIndex={0}
                >
                  {user?.email.slice(0, 2).toUpperCase()}
                </Avatar>
              </Menu.Target>
              <Menu.Dropdown>
                <Menu.Label>
                  <Text size="sm" fw={600}>{user?.email}</Text>
                  <Text size="xs" c="dimmed">{user?.role}</Text>
                </Menu.Label>
                <Menu.Divider />
                <Menu.Item
                  leftSection={<UserRound size={16} />}
                  onClick={() => void navigate('/profile')}                >
                  Profile
                </Menu.Item>
                <Menu.Item
                  leftSection={<Settings size={16} />}
                  onClick={() => void navigate('/account-details')}                >
                  Account Details
                </Menu.Item>
                <Menu.Divider />
                <Menu.Item
                  color="red"
                  leftSection={<LogOut size={16} />}
                  onClick={handleLogout}
                >
                  Sign Out
                </Menu.Item>
              </Menu.Dropdown>
            </Menu>
          </Group>
        </Group>
      </AppShell.Header>

      <AppShell.Navbar bg="#0B1739" p="md">
        <Group gap="sm" px="sm" py="md">
          <Box
            bg="#16A7A1"
            style={{ width: 38, height: 38, borderRadius: 10, display: 'grid', placeItems: 'center' }}
          >
            <Activity size={22} color="white" />
          </Box>
          <Box>
            <Title order={4} c="white">
              Growfin
            </Title>
            <Text size="xs" c="#AAB6CD">
              Email Notification
            </Text>
          </Box>
        </Group>

        <Divider color="#24365F" my="sm" />
        <Text size="xs" fw={700} c="#7F90B3" px="sm" mb="xs">
          WORKSPACE
        </Text>
        <Stack gap={2}>
          {navigation.map(({ label, path, icon }) => renderNav(label, path, icon))}
          {user?.role === 'ADMIN' &&
            renderNav('DLQ', '/dlq', ShieldAlert)}
        </Stack>

        <Box mt="auto" pt="xl">
          <Divider color="#24365F" mb="sm" />
          <Button
            fullWidth
            variant="subtle"
            color="gray"
            justify="flex-start"
            leftSection={<LogOut size={18} />}
            onClick={handleLogout}
          >
            Sign out
          </Button>
        </Box>
      </AppShell.Navbar>

      <AppShell.Main>
        <Outlet />
      </AppShell.Main>
    </AppShell>
  )
}
