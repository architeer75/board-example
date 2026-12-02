import react from '@vitejs/plugin-react';
import { defineConfig } from 'vite';
import type { Connect, Plugin } from 'vite';

// 개발 서버(9090)에서도 Swagger 를 볼 수 있도록 Swagger 관련 경로만 백엔드(8080)로 넘긴다.
// 게시판 API(/api/board/**)는 .env.development 의 VITE_API_BASE_URL 로 8080 을 직접 호출한다.
// changeOrigin: true 여야 api-docs 의 servers URL 이 8080 이 되어 Swagger "Try it out" 이 백엔드로 바로 간다.
const backend = {
  target: 'http://localhost:8080',
  changeOrigin: true,
};

/**
 * 화면은 HashRouter 이므로 어드민 화면의 실제 주소는 /#/admin 이다.
 * 개발 서버에서도 /admin 으로 들어오면 /#/admin 으로 보낸다. (운영 jar 는 백엔드 WebConfig.addViewControllers)
 */
const redirectAdmin: Connect.NextHandleFunction = (req, res, next) => {
  // @types/node 를 쓰지 않으므로 요청 주소(IncomingMessage.url)의 타입만 직접 적는다.
  const { url } = req as { url?: string };
  if (url === '/admin' || url === '/admin/') {
    res.statusCode = 302;
    res.setHeader('Location', '/#/admin');
    res.end();
    return;
  }
  next();
};

const adminRedirect: Plugin = {
  name: 'board-admin-redirect',
  configureServer(server) {
    server.middlewares.use(redirectAdmin);
  },
  configurePreviewServer(server) {
    server.middlewares.use(redirectAdmin);
  },
};

export default defineConfig({
  plugins: [react(), adminRedirect],
  build: {
    // 빌드 결과는 소스 폴더가 아닌 프로젝트 build/frontend 에 만든다. (Gradle·Maven 이 여기서 jar 의 static 으로 복사)
    outDir: '../../build/frontend',
    // outDir 이 Vite 루트(src/frontend) 밖이라 기본값으로는 이전 결과를 지우지 않으므로 명시한다.
    emptyOutDir: true,
  },
  server: {
    port: 9090,
    // 9090 을 다른 프로그램이 쓰고 있으면 다른 포트로 바꾸지 않고 실패한다. (백엔드 CORS 허용 origin 이 9090 이다)
    strictPort: true,
    proxy: {
      '/api/swagger': backend, // /api/swagger, /api/swagger-ui/**
      '/api/api-docs': backend, // /api/api-docs, /api/api-docs/swagger-config
    },
  },
});
