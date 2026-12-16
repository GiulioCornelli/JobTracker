FROM node:26-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
RUN npm run build
# L'hash dello script inline di avvio cambia a ogni build: si leggono dal <meta> CSP di index.html
RUN HASHES=$(grep -o "sha256-[A-Za-z0-9+/=]*" build/index.html | sort -u | sed "s/.*/'&'/" | tr '\n' ' ' | sed 's/ $//') \
    && test -n "$HASHES" \
    && sed "s|'__SCRIPT_HASH__'|$HASHES|g" nginx/default.conf.template > default.conf.template

FROM nginx:alpine
ENV S3_HOST=s3.localhost
COPY --from=build /app/default.conf.template /etc/nginx/templates/default.conf.template
COPY --from=build /app/build /usr/share/nginx/html
