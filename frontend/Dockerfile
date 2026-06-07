
FROM node:18-alpine as build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
ARG VITE_AUTH_URL=/api/auth
ARG VITE_CORE_API_URL=/api
ENV VITE_AUTH_URL=$VITE_AUTH_URL
ENV VITE_CORE_API_URL=$VITE_CORE_API_URL
RUN npm run build

FROM nginx:alpine
COPY --from=build /app/dist /usr/share/nginx/html
COPY nginx.conf /etc/nginx/conf.d/default.conf
EXPOSE 80
CMD ["nginx", "-g", "daemon off;"]
