# Imagem da página "Em Construção" (sem o sistema). Deploy: fly deploy -c fly.maintenance.toml
FROM nginx:alpine
COPY maintenance/nginx.conf /etc/nginx/conf.d/default.conf
COPY maintenance/index.html /usr/share/nginx/html/index.html
EXPOSE 8080
