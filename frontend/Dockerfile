FROM node:22-alpine AS build

WORKDIR /app

COPY package*.json ./
RUN npm ci --no-audit --no-fund

COPY . .

ARG APP_PUBLIC_REGISTRATION_ENABLED=false
ARG VITE_API_BASE_URL=/api/v1
ARG VITE_API_TIMEOUT_MS=15000
ARG VITE_SUBMIT_TIMEOUT_MS=180000
ARG VITE_FILE_TRANSFER_TIMEOUT_MS=0
ENV APP_PUBLIC_REGISTRATION_ENABLED=${APP_PUBLIC_REGISTRATION_ENABLED}
ENV VITE_API_BASE_URL=${VITE_API_BASE_URL}
ENV VITE_API_TIMEOUT_MS=${VITE_API_TIMEOUT_MS}
ENV VITE_SUBMIT_TIMEOUT_MS=${VITE_SUBMIT_TIMEOUT_MS}
ENV VITE_FILE_TRANSFER_TIMEOUT_MS=${VITE_FILE_TRANSFER_TIMEOUT_MS}

RUN npm run build


FROM nginx:1.27-alpine AS runtime

COPY --from=build /app/dist /usr/share/nginx/html

COPY docker/nginx.conf.template /etc/nginx/conf.d/default.conf.template
COPY docker/40-render-backend.sh /docker-entrypoint.d/40-render-backend.sh

RUN chmod +x /docker-entrypoint.d/40-render-backend.sh

EXPOSE 80

HEALTHCHECK --interval=30s --timeout=3s --start-period=10s --retries=3 \
  CMD wget -qO- http://127.0.0.1/health >/dev/null 2>&1 || exit 1
