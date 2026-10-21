package com.nsp.dashboard.shared.security

import org.springframework.security.access.prepost.PreAuthorize

/**
 * Exige uma permissão do catálogo (`RECURSO_ACAO`) para executar o endpoint.
 *
 * É avaliada na chamada do método do controller — portanto **depois** da
 * validação do corpo e **antes** de qualquer busca. Isso reproduz a ordem
 * observada no serviço analisado: 400 antes de 403 nas escritas com body, e
 * 403 antes de 404 nas rotas por id.
 */
@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
@PreAuthorize("hasAuthority('{value}') and ('{screenPermission}' == '' or hasAuthority('{screenPermission}'))")
/** Optional second authority separates an exclusive HTTP action from an operation shared by imports. */
annotation class RequiresPermission(val value: String, val screenPermission: String = "")
