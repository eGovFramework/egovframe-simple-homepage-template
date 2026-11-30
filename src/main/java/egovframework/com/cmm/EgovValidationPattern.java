package egovframework.com.cmm;

/**
 * Bean Validation 에서 공통으로 사용하는 정규식 상수
 *
 * <pre>
 * 2026.11.09 최초 생성 (화면 검증 EgovValidation.js 와 서버 검증 일치)
 * </pre>
 *
 * @author 공통서비스 개발팀
 * @since 2026.11.09
 */
public final class EgovValidationPattern {

	/**
	 * 공백 문자만으로 된 값을 거부하는 정규식 (@Pattern 용).
	 * 빈 값 · null 은 @EgovNullCheck 가 처리하므로 여기서는 통과시킨다.
	 * 공백 문자 집합은 화면 검증(EgovValidation.js required 규칙의 JavaScript String.trim)과 같다.
	 * (탭 · 줄바꿈 · 반각/전각 공백 · NBSP · 유니코드 공백 · BOM)
	 * 반각 공백 · 탭 · 줄바꿈만 입력하면 EgovBindingInitializer 의 trim 으로 빈 값이 되어 @EgovNullCheck 에서 걸리고,
	 * Java trim 이 제거하지 않는 전각 공백(U+3000) · NBSP 등은 이 정규식에서 걸린다.
	 */
	public static final String NOT_ONLY_WHITESPACE =
			"(?s)(?:|.*[^\\t\\n\\u000B\\f\\r \\u00A0\\u1680\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000\\uFEFF].*)";

	private EgovValidationPattern() {
	}

}
