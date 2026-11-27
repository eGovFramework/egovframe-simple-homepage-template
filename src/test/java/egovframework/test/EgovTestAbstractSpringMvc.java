package egovframework.test;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.util.StopWatch;
import org.springframework.web.context.WebApplicationContext;

import org.egovframe.rte.fdl.security.userdetails.EgovUserDetails;

import egovframework.com.cmm.LoginVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Spring MVC 테스트
 * 
 * @author 이백행
 * @since 2024-09-21
 */

// 다른 DB: oracle, altibase, tibero, cubrid, maria, postgres, goldilocks
@ActiveProfiles({ "mysql", "dummy" })

@ExtendWith(SpringExtension.class)
@TestMethodOrder(MethodOrderer.MethodName.class)

@WebAppConfiguration

@ContextConfiguration({

		"classpath*:egovframework/spring/com/context-*.xml",

//		"classpath*:egovframework/spring/com/idgn/context-*.xml",

//		"classpath*:egovframework/spring/com/scheduling/context-*.xml",

		"file:src/main/webapp/WEB-INF/config/egovframework/springmvc/egov-com-*.xml",

})

@RequiredArgsConstructor
@Slf4j

public class EgovTestAbstractSpringMvc {

	/**
	 * BeforeClass AfterClass
	 */
	private static final StopWatch STOP_WATCH = new StopWatch();

	/**
	 * Before After
	 */
	private final StopWatch stopWatch = new StopWatch();

	/**
	 * beanDefinitionNames
	 */
	private static String[] beanDefinitionNames;

	/**
	 * ApplicationContext
	 */
	@Autowired
	private WebApplicationContext context;

	/**
	 * 서버 측 Spring MVC 테스트 지원을 위한 주요 진입점입니다.
	 */
	protected MockMvc mockMvc;

	/**
	 * setUpBeforeClass
	 */
	@BeforeAll
	static void setUpBeforeClass() {
		STOP_WATCH.start();

		log.debug("setUpBeforeClass start");
	}

	/**
	 * tearDownAfterClass
	 */
	@AfterAll
	static void tearDownAfterClass() {
		STOP_WATCH.stop();

		if (log.isDebugEnabled()) {
			log.debug("tearDownAfterClass stop");

			log.debug("totalTimeMillis={}", STOP_WATCH.getTotalTimeMillis());
			log.debug("totalTimeSeconds={}", STOP_WATCH.getTotalTimeSeconds());
		}
	}

	/**
	 * setUp
	 */
	@BeforeEach
	void setUp() {
		stopWatch.start();

		log.debug("setUp start");

		if (beanDefinitionNames == null) {
			beanDefinitionNames = context.getBeanDefinitionNames();
			for (final String beanDefinitionName : beanDefinitionNames) {
				log.debug("beanDefinitionName={}", beanDefinitionName);
			}
			if (log.isDebugEnabled()) {
				log.debug("length={}", beanDefinitionNames.length);
			}
		}

		mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
	}

	/**
	 * tearDown
	 */
	@AfterEach
	void tearDown() {
		stopWatch.stop();

		if (log.isDebugEnabled()) {
			log.debug("tearDown stop");

			log.debug("totalTimeMillis={}", stopWatch.getTotalTimeMillis());
			log.debug("totalTimeSeconds={}", stopWatch.getTotalTimeSeconds());
		}
	}

	/**
	 * 관리자(ROLE_ADMIN) 로 인증된 요청
	 */
	protected static RequestPostProcessor admin() {
		return loginUser("admin", "ROLE_USER", "ROLE_ADMIN");
	}

	/**
	 * 지정한 권한으로 인증된 요청
	 */
	protected static RequestPostProcessor loginUser(String id, String... roles) {
		return loginUserAs(id, "USRCNFRM_00000000000", roles);
	}

	/**
	 * 지정한 고유ID(uniqId)·권한으로 인증된 요청 (인증 주체 : 표준프레임워크 실행환경 EgovUserDetails + LoginVO)
	 */
	protected static RequestPostProcessor loginUserAs(String id, String uniqId, String... roles) {
		final LoginVO loginVO = new LoginVO();
		loginVO.setId(id);
		loginVO.setName(id);
		loginVO.setUniqId(uniqId);
		final List<SimpleGrantedAuthority> authorities = Arrays.stream(roles).map(SimpleGrantedAuthority::new).toList();
		return user(new EgovUserDetails(id, "", true, true, true, true, authorities, loginVO));
	}

	/** 접근 거부 시 forward 되는 화면 (egov-security-config.properties 의 accessDeniedUrl, csrfAccessDeniedUrl) */
	protected static final String ACCESS_DENIED_URL = "/WEB-INF/jsp/cmm/error/accessDenied.jsp";

	/**
	 * Spring Security(표준프레임워크 EgovAccessDeniedHandler)가 접근을 거부하여 접근 거부 화면으로 forward 했는지 검증
	 */
	protected static ResultMatcher forbidden() {
		return forwardedUrl(ACCESS_DENIED_URL);
	}

}
