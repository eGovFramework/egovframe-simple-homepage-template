package egovframework.com.cmm.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import org.egovframe.rte.fdl.security.config.EgovSecurityConfig;
import org.egovframe.rte.fdl.security.userdetails.EgovUserDetails;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.ConfigAttribute;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.test.web.servlet.MvcResult;

import egovframework.com.cmm.LoginVO;
import egovframework.test.EgovTestAbstractSpringMvc;
import jakarta.annotation.Resource;

/**
 * 표준프레임워크 실행환경 보안(fdl-security) 인증/인가/CSRF 설정 테스트
 * (egov-security-config.properties, 내장 HSQL 기초데이터의 admin·user1 / 1 계정 사용)
 */
class EgovSecurityConfigTest extends EgovTestAbstractSpringMvc {

	private static final String LOGIN = "/uat/uia/actionLogin.do";
	private static final String LOGIN_PAGE = "**/uat/uia/egovLoginUsr.do";

	@Autowired
	private EgovSecurityConfig egovSecurityConfig;

	@Resource(name = "requestMap")
	private Map<RequestMatcher, List<ConfigAttribute>> requestMap;

	@Test
	@DisplayName("보안 설정 파일(egov-security-config.properties)을 읽는다")
	void readSecurityConfig() {
		assertEquals("/uat/uia/egovLoginUsr.do", egovSecurityConfig.getLoginUrl());
		assertEquals("bcrypt", egovSecurityConfig.getHash());
		assertTrue(egovSecurityConfig.isCsrf());
	}

	@Test
	@DisplayName("URL 권한 규칙을 DB(LETTNROLEINFO, LETTNAUTHORROLERELATE)에서 정렬순서대로 읽는다")
	void loadUrlRulesFromDb() {
		assertEquals(8, requestMap.size());
		List<String> authorities = requestMap.values().stream().map(list -> list.get(0).getAttribute()).toList();
		assertEquals(List.of("ROLE_ADMIN", "ROLE_USER", "ROLE_USER", "ROLE_USER", "ROLE_ADMIN", "ROLE_ADMIN", "ROLE_USER", "ROLE_ADMIN"), authorities);
	}

	@Test
	@DisplayName("관리자로 로그인하면 권한 계층으로 ROLE_USER 도 부여되고, 사용자 정보는 LoginVO 로 매핑된다")
	void loginSuccess() throws Exception {
		MvcResult result = mockMvc.perform(formLogin(LOGIN).user("admin").password("1"))
				.andExpect(authenticated().withUsername("admin").withRoles("USER", "ADMIN"))
				.andExpect(redirectedUrl("/cmm/main/mainPage.do"))
				.andReturn();

		SecurityContext securityContext = (SecurityContext) result.getRequest().getSession()
				.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
		EgovUserDetails principal = (EgovUserDetails) securityContext.getAuthentication().getPrincipal();
		LoginVO loginVO = (LoginVO) principal.getEgovUserVO();
		assertEquals("admin", loginVO.getId());
		assertEquals("USRCNFRM_00000000000", loginVO.getUniqId());
		assertNull(principal.getPassword(), "인증 후 비밀번호 제거");
	}

	@Test
	@DisplayName("일반 사용자로 로그인하면 ROLE_USER 만 부여된다")
	void loginUser() throws Exception {
		mockMvc.perform(formLogin(LOGIN).user("user1").password("1"))
				.andExpect(authenticated().withUsername("user1").withRoles("USER"));
	}

	@Test
	@DisplayName("비밀번호가 틀리면 인증되지 않고 로그인 화면(error)으로 이동한다")
	void loginFailure() throws Exception {
		mockMvc.perform(formLogin(LOGIN).user("admin").password("wrong"))
				.andExpect(unauthenticated())
				.andExpect(redirectedUrl("/uat/uia/egovLoginUsr.do?error"));
	}

	@Test
	@DisplayName("CSRF 토큰 없는 로그인 요청은 거부된다")
	void loginWithoutCsrf() throws Exception {
		mockMvc.perform(post(LOGIN).param("username", "admin").param("password", "1"))
				.andExpect(forbidden())
				.andExpect(unauthenticated());
	}

	@Test
	@DisplayName("비로그인 사용자가 관리자 기능에 접근하면 로그인 화면으로 이동한다")
	void anonymousAdminPage() throws Exception {
		mockMvc.perform(get("/cop/bbs/SelectBBSMasterInfs.do"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrlPattern(LOGIN_PAGE));
	}

	@Test
	@DisplayName("permitAllList 에 없고 DB 규칙도 없는 URL 은 로그인이 필요하다")
	void unlistedUrlRequiresLogin() throws Exception {
		mockMvc.perform(get("/sec/unknown.do"))
				.andExpect(redirectedUrlPattern(LOGIN_PAGE));
	}

	@Test
	@DisplayName("permitAllList 의 화면은 비로그인 사용자도 접근할 수 있다")
	void permitAllPages() throws Exception {
		mockMvc.perform(get("/cmm/main/mainPage.do")).andExpect(status().isOk());
		mockMvc.perform(get("/uat/uia/egovLoginUsr.do")).andExpect(status().isOk());
	}

	@Test
	@DisplayName("관리자 권한이 없는 사용자는 관리자 기능에 접근할 수 없다")
	void userAdminPage() throws Exception {
		mockMvc.perform(get("/cop/com/selectTemplateInfs.do").with(loginUser("user1", "ROLE_USER")))
				.andExpect(forbidden());
	}

	@Test
	@DisplayName("관리자는 CSRF 토큰 없이 상태 변경 요청을 할 수 없다")
	void adminPostWithoutCsrf() throws Exception {
		mockMvc.perform(post("/cop/bbs/insertBBSMasterInf.do").with(admin()))
				.andExpect(forbidden());
	}

	@Test
	@DisplayName("로그아웃하면 메인으로 이동한다")
	void logoutRedirect() throws Exception {
		mockMvc.perform(post("/uat/uia/actionLogout.do").with(admin()).with(csrf()))
				.andExpect(unauthenticated())
				.andExpect(redirectedUrl("/cmm/main/mainPage.do"));
	}
}
