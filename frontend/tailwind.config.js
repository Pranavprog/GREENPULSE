/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{js,ts,jsx,tsx}'],
  theme: {
    extend: {
      colors: {
        charcoal: {
          950: '#090D0C',
          900: '#0E1412',
          850: '#131C19',
          800: '#182420',
          700: '#22332D',
        },
        forest: {
          900: '#0F2E1E',
          800: '#14432B',
          700: '#166534',
          600: '#15803D',
        },
        emeraldPulse: {
          400: '#34D399',
          500: '#10B981',
          600: '#059669',
        },
      },
      fontFamily: {
        sans: ['Inter', 'system-ui', '-apple-system', 'Segoe UI', 'sans-serif'],
        mono: ['JetBrains Mono', 'Fira Code', 'Consolas', 'monospace'],
      },
    },
  },
  plugins: [],
};
