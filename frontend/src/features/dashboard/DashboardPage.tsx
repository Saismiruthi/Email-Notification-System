import { Alert, Button, Grid, Group, Skeleton, Stack, Text, Title } from '@mantine/core'
import { useQuery } from '@tanstack/react-query'
import {
  Ban,
  CheckCircle2,
  Clock3,
  Inbox,
  MailCheck,
  RefreshCw,
  TriangleAlert,
} from 'lucide-react'
import { useState } from 'react'
import { getAnalyticsSummary, getDailyActivity, getDateRange } from '../../api/analytics.api'
import { getRecentEmails } from '../../api/dashboard.api'
import { useAuth } from '../../auth/useAuth'
import type { AnalyticsSummary, EmailHistoryItem } from '../../types/dashboard'
import { ActivityChart } from './ActivityChart'
import { EmailDetailDrawer } from './EmailDetailDrawer'
import { KpiCard } from './KpiCard'
import { RecentEmailTable } from './RecentEmailTable'

const dashboardDate = new Date()

const todayRange = () => {
  const date = dashboardDate
  const value = `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`
  return { fromDate: value, toDate: value }
}

const initialTodayRange = todayRange()
const initialSevenDayRange = getDateRange(7)
const initialCurrentDate = new Intl.DateTimeFormat(undefined, { dateStyle: 'full' }).format(dashboardDate)

export function DashboardPage() {
  const { user } = useAuth()
  const [selectedEmail, setSelectedEmail] = useState<EmailHistoryItem | null>(null)
  const isAdmin = user?.role === 'ADMIN'
  const sevenDayRange = initialSevenDayRange
  const today = initialTodayRange
  const currentDate = initialCurrentDate
  const summaryTodayQuery = useQuery({
    queryKey: ['analytics', 'summary', 'today', today],
    queryFn: () => getAnalyticsSummary(today.fromDate, today.toDate),
    enabled: isAdmin,
  })
  const summarySevenDayQuery = useQuery({
    queryKey: ['analytics', 'summary', 'seven-day', sevenDayRange],
    queryFn: () => getAnalyticsSummary(sevenDayRange.fromDate, sevenDayRange.toDate),
    enabled: isAdmin,
  })
  const dailyQuery = useQuery({
    queryKey: ['analytics', 'daily', sevenDayRange],
    queryFn: () => getDailyActivity(sevenDayRange.fromDate, sevenDayRange.toDate),
    enabled: isAdmin,
  })

  const history = useQuery({
    queryKey: ['emails', 'recent', 20],
    queryFn: () => getRecentEmails(0, 20),
  })

  const summaryToday = summaryTodayQuery.data as AnalyticsSummary | undefined
  const summarySevenDay = summarySevenDayQuery.data as AnalyticsSummary | undefined
  const daily = dailyQuery.data ?? []
  const analyticsLoading = summaryTodayQuery.isLoading || summarySevenDayQuery.isLoading || dailyQuery.isLoading
  const analyticsError = [summaryTodayQuery, summarySevenDayQuery, dailyQuery].find((query) => query.isError)

  const refresh = () => {
    summaryTodayQuery.refetch()
    summarySevenDayQuery.refetch()
    dailyQuery.refetch()
    history.refetch()
  }

  if (!isAdmin) {
    return (
      <Stack>
        <Title order={2}>Email Overview</Title>
        <Alert color="blue" title="Analytics access restricted">
          Analytics are available to ADMIN users. Email history may remain available according to your permissions.
        </Alert>
        {history.isLoading ? <Skeleton height={300} /> : (
          <RecentEmailTable emails={history.data?.content ?? []} onSelect={setSelectedEmail} />
        )}
        <EmailDetailDrawer email={selectedEmail} onClose={() => setSelectedEmail(null)} />
      </Stack>
    )
  }

  return (
    <Stack gap="lg">
      <Group justify="space-between" align="flex-start" wrap="wrap">
        <div>
          <Title order={2}>Email Overview</Title>
          <Text c="dimmed">Monitor email delivery and system activity.</Text>
          <Text size="sm" c="dimmed" mt={4}>
            {currentDate}
          </Text>
        </div>
        <Button leftSection={<RefreshCw size={16} />} variant="default" onClick={refresh} fullWidth>
          Refresh
        </Button>
      </Group>

      {analyticsError && (
        <Alert color="red" title="Unable to load analytics">
          The analytics service returned an error.{' '}
          <Button size="xs" variant="light" onClick={refresh}>Retry</Button>
        </Alert>
      )}

      {analyticsLoading ? (
        <Grid>
          {Array.from({ length: 7 }).map((_, index) => (
            <Grid.Col key={index} span={{ base: 12, sm: 6, md: 4, lg: 3 }}>
              <Skeleton height={128} radius="md" />
            </Grid.Col>
          ))}
        </Grid>
      ) : summaryToday && summarySevenDay ? (
        <Grid>
          <Grid.Col span={{ base: 12, sm: 6, md: 4, lg: 3 }}>
            <KpiCard label="Total emails today" value={summaryToday.totalEmails} icon={Inbox} color="blue" />
          </Grid.Col>
          <Grid.Col span={{ base: 12, sm: 6, md: 4, lg: 3 }}>
            <KpiCard label="Queued today" value={summaryToday.queued} icon={Clock3} color="blue" />
          </Grid.Col>
          <Grid.Col span={{ base: 12, sm: 6, md: 4, lg: 3 }}>
            <KpiCard label="Processing today" value={summaryToday.processing} icon={RefreshCw} color="yellow" />
          </Grid.Col>
          <Grid.Col span={{ base: 12, sm: 6, md: 4, lg: 3 }}>
            <KpiCard label="Sent today" value={summaryToday.sent} icon={MailCheck} color="teal" />
          </Grid.Col>
          <Grid.Col span={{ base: 12, sm: 6, md: 4, lg: 3 }}>
            <KpiCard label="Failed today" value={summaryToday.failed} icon={TriangleAlert} color="red" />
          </Grid.Col>
          <Grid.Col span={{ base: 12, sm: 6, md: 4, lg: 3 }}>
            <KpiCard label="Cancelled today" value={summaryToday.cancelled} icon={Ban} color="gray" />
          </Grid.Col>
          <Grid.Col span={{ base: 12, sm: 6, md: 4, lg: 3 }}>
            <KpiCard label="Seven-day success rate" value={summarySevenDay.successRate} icon={CheckCircle2} color="teal" suffix="%" hint={`${summarySevenDay.totalEmails.toLocaleString()} emails in 7 days`} />
          </Grid.Col>
        </Grid>
      ) : null}

      {analyticsLoading ? <Skeleton height={390} /> : <ActivityChart data={daily} />}

      {history.isLoading ? (
        <Skeleton height={380} />
      ) : history.isError ? (
        <Alert color="red" title="Unable to load recent email activity">
          <Button size="xs" variant="light" onClick={() => history.refetch()}>Retry</Button>
        </Alert>
      ) : (
        <RecentEmailTable emails={history.data?.content ?? []} onSelect={setSelectedEmail} />
      )}

      <EmailDetailDrawer email={selectedEmail} onClose={() => setSelectedEmail(null)} />
    </Stack>
  )
}
