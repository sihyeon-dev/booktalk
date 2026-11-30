import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  server: {
    // 백엔드 CORS가 http://localhost:5173만 허용하므로 포트가 사용 중이면
    // 다른 포트로 넘어가지 않고 실패하게 한다(dev-setup.md 5장).
    port: 5173,
    strictPort: true,
  },
})
