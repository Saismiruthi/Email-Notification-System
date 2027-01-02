import { Alert, Anchor, Button, PasswordInput, Stack, Text, TextInput } from '@mantine/core'
import { zodResolver } from '@hookform/resolvers/zod'
import { AxiosError } from 'axios'
import { useState } from 'react'
import { Controller, useForm } from 'react-hook-form'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { z } from 'zod'
import { login } from '../api/auth.api'
import { useAuth } from '../auth/useAuth'
import type { ApiErrorResponse } from '../types/errors'
import { AuthPageShell } from './AuthPageShell'

const schema = z.object({
  email: z.email('Enter a valid email address'),
  password: z.string().min(1, 'Password is required'),
})

type FormValues = z.infer<typeof schema>

export function LoginPage() {
  const [serverError, setServerError] = useState('')
  const { loginWithToken } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const {
    control,
    handleSubmit,
    formState: { isSubmitting },
  } = useForm<FormValues>({
      resolver: zodResolver(schema),
      defaultValues: {
          email: '',
          password: '',
      },
  })

  const onSubmit = async (values: FormValues) => {
    setServerError('')
    try {
      const response = await login(values)
        await loginWithToken(response.accessToken)
        const destination = (
            location.state as { from?: { pathname?: string } } | null
        )?.from?.pathname
        await navigate(destination ?? '/dashboard', { replace: true })    } catch (error) {
      const apiError = (error as AxiosError<ApiErrorResponse>).response?.data
      setServerError(apiError?.message ?? 'Unable to sign in. Check your connection and try again.')
    }
  }

  return (
    <AuthPageShell title="Welcome back" subtitle="Sign in to manage transactional email delivery">
      {serverError && (
        <Alert color="red" mb="md" variant="light">
          {serverError}
        </Alert>
      )}
      <form onSubmit={handleSubmit(onSubmit)} noValidate>
        <Stack>
          <Controller
            name="email"
            control={control}
            render={({ field, fieldState }) => (
              <TextInput
                {...field}
                label="Email address"
                placeholder="you@company.com"
                error={fieldState.error?.message}
                autoComplete="email"
                required
              />
            )}
          />
          <Controller
            name="password"
            control={control}
            render={({ field, fieldState }) => (
              <PasswordInput
                {...field}
                label="Password"
                placeholder="Enter your password"
                error={fieldState.error?.message}
                autoComplete="current-password"
                required
              />
            )}
          />
          <Button type="submit" loading={isSubmitting} fullWidth>
            Sign in
          </Button>
          <Text ta="center" size="sm">
            New to Growfin?{' '}
            <Anchor component={Link} to="/register">
              Create an account
            </Anchor>
          </Text>
        </Stack>
      </form>
    </AuthPageShell>
  )
}
