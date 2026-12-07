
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


# Stage 2 : Exécution avec Node.js et Vite Preview
FROM node:22-alpine AS runtime

WORKDIR /app

ENV NODE_ENV=production

# Récupération des fichiers nécessaires
COPY --from=build /app/node_modules ./node_modules
COPY --from=build /app/package.json ./package.json
COPY --from=build /app/vite.config.ts ./vite.config.ts
COPY --from=build /app/dist ./dist

# Port du serveur frontend
EXPOSE 4173

# Démarrage du frontend
CMD ["./node_modules/.bin/vite", "preview", "--host", "0.0.0.0", "--port", "4173", "--strictPort"]
