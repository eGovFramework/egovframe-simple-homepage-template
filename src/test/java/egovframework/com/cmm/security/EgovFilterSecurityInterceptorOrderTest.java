package egovframework.com.cmm.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

import javax.servlet.Filter;

import org.egovframe.rte.fdl.security.intercept.EgovReloadableFilterInvocationSecurityMetadataSource;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.ConfigAttribute;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.security.web.access.intercept.FilterSecurityInterceptor;

import egovframework.test.EgovTestAbstractSpringMvc;

/**
 * 기동 로그 경고 "Filters at position 12 and 13 are both instances of FilterSecurityInterceptor" 원인 고정 테스트
 *
 * 실행환경 4.3.2 egov-security 네임스페이스(EgovSecurityHttp)가 만드는 &lt;http&gt; 에는 intercept-url 이 없으므로
 * Spring Security 가 기본 FilterSecurityInterceptor(빈 규칙)를 만들고, 실행환경이 DB 규칙 인터셉터를
 * &lt;custom-filter before="FILTER_SECURITY_INTERCEPTOR"/&gt; 로 그 앞에 추가해 2개가 된다.
 * DB 규칙 인터셉터가 먼저 실행되고, 두 인터셉터 모두 observeOncePerRequest(같은 요청 속성 키)를 사용하므로
 * 뒤의 기본 인터셉터는 실제 인가를 하지 않는다. (인가는 DB 규칙 1회)
 */
@DisplayName("FilterSecurityInterceptor 중복 경고 원인 (실행환경 4.3.2 네임스페이스 구조)")
class EgovFilterSecurityInterceptorOrderTest extends EgovTestAbstractSpringMvc {

	@Autowired
	private FilterChainProxy springSecurityFilterChain;

	private List<FilterSecurityInterceptor> interceptors() {
		List<Filter> filters = springSecurityFilterChain.getFilters("/cop/bbs/selectBoardList.do");
		return filters.stream().filter(FilterSecurityInterceptor.class::isInstance)
				.map(FilterSecurityInterceptor.class::cast).collect(Collectors.toList());
	}

	@Test
	@DisplayName("인터셉터는 2개이고, DB 규칙 인터셉터가 먼저 실행된다")
	void dbInterceptorRunsFirst() {
		List<FilterSecurityInterceptor> interceptors = interceptors();
		assertEquals(2, interceptors.size());
		assertTrue(interceptors.get(0).getSecurityMetadataSource() instanceof EgovReloadableFilterInvocationSecurityMetadataSource);
		assertFalse(interceptors.get(1).getSecurityMetadataSource() instanceof EgovReloadableFilterInvocationSecurityMetadataSource);
	}

	@Test
	@DisplayName("뒤의 기본 인터셉터는 규칙이 없고, 두 인터셉터 모두 요청당 1회만 동작한다")
	void defaultInterceptorIsEmptyAndObservesOncePerRequest() {
		List<FilterSecurityInterceptor> interceptors = interceptors();
		Collection<ConfigAttribute> defaultRules = interceptors.get(1).getSecurityMetadataSource().getAllConfigAttributes();
		assertTrue(defaultRules == null || defaultRules.isEmpty(), "기본 인터셉터 규칙: " + defaultRules);
		assertFalse(interceptors.get(0).getSecurityMetadataSource().getAllConfigAttributes().isEmpty());
		assertTrue(interceptors.get(0).isObserveOncePerRequest());
		assertTrue(interceptors.get(1).isObserveOncePerRequest());
	}
}
