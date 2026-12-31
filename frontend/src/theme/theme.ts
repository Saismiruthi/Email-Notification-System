import { createTheme } from '@mantine/core'
import { colors } from './tokens'

export const theme = createTheme({
  primaryColor: 'teal',
  fontFamily: 'Inter, ui-sans-serif, system-ui, sans-serif',
  headings: {
    fontFamily: 'Inter, ui-sans-serif, system-ui, sans-serif',
  },
  defaultRadius: 'md',
  colors: {
    teal: [
      '#E7F8F7',
      '#CFF1EF',
      '#A7E4E1',
      '#78D5D1',
      '#4EC5C0',
      colors.teal,
      '#128F8A',
      '#087F7A',
      '#066966',
      '#045451',
    ],
  },
  components: {
    Button: {
      defaultProps: { radius: 'md' },
      styles: { root: { fontWeight: 600 } },
    },
    Paper: {
      defaultProps: { radius: 'md' },
    },
  },
})
