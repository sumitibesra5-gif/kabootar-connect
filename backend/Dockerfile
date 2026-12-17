FROM node:22-alpine
WORKDIR /app
COPY package*.json ./
RUN npm install --production=false
COPY tsconfig.json ./
COPY src ./src
RUN npm run build
COPY src/db/migrations ./dist/db/migrations
COPY src/public ./dist/public
EXPOSE 4000 51820/udp
CMD ["sh", "-c", "node dist/db/migrate.js && node dist/server.js"]
