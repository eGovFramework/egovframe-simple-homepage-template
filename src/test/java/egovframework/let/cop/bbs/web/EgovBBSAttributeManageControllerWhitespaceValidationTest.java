package egovframework.let.cop.bbs.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.util.Locale;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.validation.BindingResult;

import egovframework.com.cmm.EgovMessageSource;
import egovframework.test.EgovTestAbstractSpringMvc;

/**
 * [게시판생성관리] 화면 검증(EgovValidation.js)과 같은 기준으로 서버가 필수값 · 숫자를 검증하는지 확인
 * (EgovValidationControllerAdvice 메시지 변환 · EgovBindingInitializer trim 포함)
 */
class EgovBBSAttributeManageControllerWhitespaceValidationTest extends EgovTestAbstractSpringMvc {

	private static final String VIEW = "cop/bbs/EgovBoardMstrRegist";

	@Autowired
	private EgovMessageSource egovMessageSource;

	/** bbsNm · posblAtchFileNumber 만 지정하고 나머지는 정상값으로 등록 요청한다. */
	private static MockHttpServletRequestBuilder insert(String bbsNm, String posblAtchFileNumber) {
		return post("/cop/bbs/insertBBSMasterInf.do").with(admin()).with(csrf()).param("bbsNm", bbsNm)
				.param("bbsIntrcn", "intro").param("bbsTyCode", "BBST01").param("bbsAttrbCode", "BBSA02")
				.param("replyPosblAt", "Y").param("fileAtchPosblAt", "Y")
				.param("posblAtchFileNumber", posblAtchFileNumber).param("tmplatNm", "t");
	}

	private BindingResult perform(MockHttpServletRequestBuilder request) throws Exception {
		MvcResult result = mockMvc.perform(request).andReturn();
		assertEquals(VIEW, result.getModelAndView().getViewName(), "검증 오류로 등록 화면을 다시 보여준다.");
		return (BindingResult) result.getModelAndView().getModel().get(BindingResult.MODEL_KEY_PREFIX + "boardMaster");
	}

	@Test
	void 공백만입력한_게시판명은_오류() throws Exception {
		String label = egovMessageSource.getMessage("cop.bbsNm");
		// 반각 공백 · 탭은 trim 후 빈 값(@EgovNullCheck), 전각 공백 · NBSP 는 @Pattern 에서 오류 1건 (메시지 동일)
		for (String blank : new String[] { "   ", " \t ", "　　", " " }) {
			BindingResult errors = perform(insert(blank, "1"));
			assertEquals(1, errors.getErrorCount(), "공백 입력 [" + blank + "] 오류 건수");
			assertEquals(label, errors.getFieldError("bbsNm").getDefaultMessage());
		}
	}

	@Test
	void 첨부가능파일숫자_음수는_오류() throws Exception {
		BindingResult errors = perform(insert("name", "-1"));
		assertEquals(1, errors.getErrorCount());
		assertEquals(egovMessageSource.getMessage("cop.posblAtchFileNumber"),
				errors.getFieldError("posblAtchFileNumber").getDefaultMessage());
	}

	@Test
	void 메시지키_validation_required_가_변환된다() {
		// Board 의 @Pattern(message="{validation.required}") 는 EgovValidationControllerAdvice 가 이 메시지로 바꾼다.
		// JVM 기본 로케일과 무관하게 한국어 메시지로 검증한다.
		assertEquals("필수입력항목입니다.", egovMessageSource.getReloadableResourceBundleMessageSource()
				.getMessage("validation.required", null, Locale.KOREAN));
	}

}
