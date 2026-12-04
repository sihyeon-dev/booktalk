# 북톡 프론트 이미지 (배포: dev/deploy/docker-compose.yml)
# 1단계: Vite로 정적 파일(dist/)을 만든다. alpine(musl) 대신 glibc 이미지를 써서 Vite·oxlint의 네이티브 모듈 문제를 피한다.
FROM node:24-slim AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
RUN npm run build

# 2단계: 만들어진 파일을 nginx가 내려 준다. API 주소는 코드에 박혀 있지 않고 같은 주소를 쓴다(src/api/client.js).
FROM nginx:1.27-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 80
