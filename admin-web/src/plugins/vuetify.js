import 'vuetify/styles'
import { createVuetify } from 'vuetify'
import { aliases, mdi } from 'vuetify/iconsets/mdi-svg'

// The apps' palette (design.md §1): black frame, lime for what needs attention,
// mist behind anything you can press, red only for trouble.
export default createVuetify({
  icons: { defaultSet: 'mdi', aliases, sets: { mdi } },
  theme: {
    defaultTheme: 'patulod',
    themes: {
      patulod: {
        dark: false,
        colors: {
          primary: '#000000',
          'on-primary': '#FFFFFF',
          secondary: '#D5E970',
          'on-secondary': '#000000',
          background: '#F3F3F3',
          surface: '#FFFFFF',
          error: '#D13F3A',
          success: '#3F6B10',
          warning: '#A15C00',
          info: '#1F5F9E',
          lime: '#D5E970',
          mist: '#F3F3F3',
          line: '#E6E6E6',
        },
      },
    },
  },
  defaults: {
    VBtn: { rounded: 'lg', flat: true, class: 'text-none' },
    VCard: { rounded: 'xl', flat: true },
    VTextField: { variant: 'outlined', density: 'comfortable', color: 'primary' },
    VTextarea: { variant: 'outlined', color: 'primary' },
    VChip: { rounded: 'md', size: 'small', variant: 'flat' },
  },
})
