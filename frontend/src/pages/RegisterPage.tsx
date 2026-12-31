import { Alert, Anchor, Button, PasswordInput, Stack, Text, TextInput } from '@mantine/core'
import { zodResolver } from '@hookform/resolvers/zod'
import { AxiosError } from 'axios'
import { useState } from 'react'
import { Controller, useForm } from 'react-hook-form'
import { Link, useNavigate } from 'react-router-dom'
import { z } from 'zod'
import { register as registerAccount } from '../api/auth.api'
import type { ApiErrorResponse } from '../types/errors'
import { AuthPageShell } from './AuthPageShell'

const schema = z.object({
  email: z.email('Enter a valid email address'),
  password: z.string().min(8, 'Password must contain at least 8 characters').max(72),
})

type FormValues = z.infer<typeof schema>

export function RegisterPage() {
  const [serverError, setServerError] = useState('')
  const navigate = useNavigate()
  const {
    control,
    handleSubmit,
    formState: { isSubmitting },
  } = useForm<FormValues>({ resolver: zodResolver(schema) })

  const onSubmit = async (values: FormValues) => {
    setServerError('')
    try {
      await registerAccount(values)
      navigate('/login', { replace: true, state: { registered: true } })
    } catch (error) {
      const apiError = (error as AxiosError<ApiErrorResponse>).response?.data
      setServerError(apiError?.message ?? 'Unable to create your account. Please try again.')
    }
  }

  return (
    <AuthPageShell title="Create your account" subtitle="Registration creates a standard USER account">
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
                placeholder="At least 8 characters"
                error={fieldState.error?.message}
                autoComplete="new-password"
                required
              />
            )}
          />
          <Button type="submit" loading={isSubmitting} fullWidth>
            Create account
          </Button>
          <Text ta="center" size="sm">
            Already have an account?{' '}
            <Anchor component={Link} to="/login">
              Sign in
            </Anchor>
          </Text>
        </Stack>
      </form>
    </AuthPageShell>
  )
}
