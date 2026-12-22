import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// The backend's CORS rule allows only http://localhost:5173, so never fall back to another port.
export default defineConfig({ plugins: [react()], server: { port: 5173, strictPort: true } })
