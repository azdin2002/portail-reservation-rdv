
# Stage 1 : Build de l'application React
FROM node:22-alpine AS build

WORKDIR /app

# Installation des dépendances
COPY package*.json ./
RUN npm ci

# Copie du code source
COPY . .

# URL relative de l'API
ARG VITE_API_BASE_URL=/api
ENV VITE_API_BASE_URL=${VITE_API_BASE_URL}

# Compilation de l'application
RUN npm run build


# Stage 2 : serveur statique non-root (plus de vite preview ni node_modules)
FROM nginxinc/nginx-unprivileged:1.28-alpine AS runtime

COPY --from=build /app/dist /usr/share/nginx/html
COPY nginx.conf /etc/nginx/conf.d/default.conf

USER 101

EXPOSE 8080
