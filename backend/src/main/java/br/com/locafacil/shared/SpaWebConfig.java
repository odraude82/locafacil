package br.com.locafacil.shared;

import java.io.IOException;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

/**
 * Serve o build do Angular (copiado para {@code classpath:/static} na imagem Docker). Rotas do Angular
 * sem arquivo correspondente, como {@code /imoveis/3}, devolvem o {@code index.html} para o roteador do
 * Angular resolver. Caminhos da API e arquivos com extensão que não existem continuam respondendo 404.
 */
@Configuration(proxyBeanMethods = false)
class SpaWebConfig implements WebMvcConfigurer {

	@Override
	public void addResourceHandlers(ResourceHandlerRegistry registry) {
		registry.addResourceHandler("/**")
			.addResourceLocations("classpath:/static/")
			.resourceChain(true)
			.addResolver(new SpaFallbackResolver());
	}

	private static final class SpaFallbackResolver extends PathResourceResolver {

		@Override
		protected Resource getResource(String resourcePath, Resource location) throws IOException {
			Resource requested = location.createRelative(resourcePath);
			if (requested.exists() && requested.isReadable()) {
				return requested;
			}
			if (resourcePath.startsWith("api/") || resourcePath.contains(".")) {
				return null;
			}
			Resource index = location.createRelative("index.html");
			return index.exists() ? index : null;
		}

	}

}
