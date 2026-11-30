package egovframework.test;

import java.util.Arrays;
import java.util.List;

import egovframework.com.cmm.LoginVO;
import egovframework.com.cmm.service.EgovUserDetailsService;

/**
 * 테스트 전용 EgovUserDetailsService : 항상 로그인한 더미 관리자를 반환한다.
 * <p>
 * 인증을 우회하므로 운영 코드(src/main)에 두지 않는다.
 * EgovProperties 가 egovframework.com.cmm.service 패키지 위치로 globals.properties 를 찾으므로
 * 테스트 클래스는 해당 패키지(및 하위 패키지)에 두지 않는다.
 * (test-context-egovuserdetailshelper.xml 에서 사용)
 * </p>
 *
 * @author 공통서비스 개발팀 서준식
 * @since 2011. 8. 12.
 */
public class EgovTestUserDetailsServiceImpl implements EgovUserDetailsService {

	@Override
	public Object getAuthenticatedUser() {
		LoginVO loginVO = new LoginVO();
		loginVO.setId("TEST1");
		loginVO.setUserSe("USR");
		loginVO.setEmail("egovframe@nia.or.kr");
		loginVO.setName("더미사용자");
		loginVO.setOrgnztId("ORGNZT_0000000000000");
		loginVO.setUniqId("USRCNFRM_00000000000");
		return loginVO;
	}

	@Override
	public List<String> getAuthorities() {
		return Arrays.asList("ROLE_ADMIN", "ROLE_USER");
	}

	@Override
	public Boolean isAuthenticated() {
		return true;
	}

}
