package egovframework.com.cmm.filter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import org.springframework.web.multipart.MultipartResolver;

import egovframework.com.cmm.web.EgovMultipartResolver;

/**
 * EgovMultipartFilter + EgovMultipartResolver : multipart 파싱 제한과 거부 시 400 / 413 응답
 * - 파트 수 : globals.properties Globals.fileUpload.maxPartCount = 100
 * - 파트 헤더 크기 : commons-fileupload 1.6.0 기본 512 byte
 */
@DisplayName("multipart 거부 응답 상태 (400 / 413)")
class EgovMultipartFilterTest {

	private static final String BOUNDARY = "egovBoundary";

	private final EgovMultipartResolver resolver = new EgovMultipartResolver();

	/** 테스트용 : 스프링 컨텍스트 대신 직접 만든 resolver 를 사용 */
	private final EgovMultipartFilter filter = new EgovMultipartFilter() {
		@Override
		protected MultipartResolver lookupMultipartResolver(HttpServletRequest request) {
			return resolver;
		}
	};

	/** 텍스트 파트 textParts 개 + (fileName 이 있으면) 파일 1개, 첫 파트 헤더에 headerPad 길이 패딩 */
	private static MockHttpServletRequest multipart(int textParts, int headerPad, String fileName, int fileSize) throws IOException {
		ByteArrayOutputStream body = new ByteArrayOutputStream();
		for (int i = 0; i < textParts; i++) {
			StringBuilder part = new StringBuilder("--" + BOUNDARY + "\r\nContent-Disposition: form-data; name=\"field" + i + "\"\r\n");
			if (i == 0 && headerPad > 0) {
				part.append("X-Pad: ");
				for (int p = 0; p < headerPad; p++) {
					part.append('x');
				}
				part.append("\r\n");
			}
			part.append("\r\nv").append(i).append("\r\n");
			body.write(part.toString().getBytes(StandardCharsets.UTF_8));
		}
		if (fileName != null) {
			body.write(("--" + BOUNDARY + "\r\nContent-Disposition: form-data; name=\"file_1\"; filename=\"" + fileName
					+ "\"\r\nContent-Type: application/octet-stream\r\n\r\n").getBytes(StandardCharsets.UTF_8));
			for (int i = 0; i < fileSize; i++) {
				body.write('a');
			}
			body.write("\r\n".getBytes(StandardCharsets.UTF_8));
		}
		body.write(("--" + BOUNDARY + "--\r\n").getBytes(StandardCharsets.UTF_8));

		MockHttpServletRequest request = new MockHttpServletRequest("POST", "/cop/bbs/insertBoardArticle.do");
		request.setContentType("multipart/form-data; boundary=" + BOUNDARY);
		request.setContent(body.toByteArray());
		return request;
	}

	private MockHttpServletResponse run(MockHttpServletRequest request, MockFilterChain chain) throws Exception {
		MockHttpServletResponse response = new MockHttpServletResponse();
		filter.doFilter(request, response, chain);
		return response;
	}

	@Test
	@DisplayName("정상 multipart 요청은 파싱된 요청으로 다음 필터에 전달된다")
	void passesValidRequest() throws Exception {
		MockFilterChain chain = new MockFilterChain();
		MockHttpServletResponse response = run(multipart(3, 0, "ok.png", 10), chain);
		assertEquals(200, response.getStatus());
		assertTrue(chain.getRequest() instanceof MultipartHttpServletRequest);
		assertEquals("v0", chain.getRequest().getParameter("field0"));
	}

	@Test
	@DisplayName("최대 파트 수(100) 이내의 요청은 정상 파싱된다")
	void allowsMaxPartCount() throws Exception {
		MockFilterChain chain = new MockFilterChain();
		MockHttpServletResponse response = run(multipart(100, 0, null, 0), chain);
		assertEquals(200, response.getStatus());
		assertEquals(100, chain.getRequest().getParameterMap().size());
	}

	@Test
	@DisplayName("파트 수 초과(101)는 400 이고 다음 필터를 실행하지 않는다")
	void tooManyPartsIs400() throws Exception {
		MockFilterChain chain = new MockFilterChain();
		MockHttpServletResponse response = run(multipart(101, 0, null, 0), chain);
		assertEquals(400, response.getStatus());
		assertNull(chain.getRequest());
	}

	@Test
	@DisplayName("파트 헤더 512 byte 초과는 413 이 아니라 400 이다")
	void oversizedPartHeaderIs400() throws Exception {
		MockFilterChain chain = new MockFilterChain();
		MockHttpServletResponse response = run(multipart(1, 600, null, 0), chain);
		assertEquals(400, response.getStatus());
		assertNull(chain.getRequest());
	}

	@Test
	@DisplayName("허용되지 않은 확장자는 400 이다")
	void disallowedExtensionIs400() throws Exception {
		MockFilterChain chain = new MockFilterChain();
		MockHttpServletResponse response = run(multipart(1, 0, "evil.jsp", 10), chain);
		assertEquals(400, response.getStatus());
		assertNull(chain.getRequest());
	}

	@Test
	@DisplayName("요청 전체 크기 초과는 413 이다")
	void requestTooLargeIs413() throws Exception {
		resolver.setMaxUploadSize(200);
		MockFilterChain chain = new MockFilterChain();
		MockHttpServletResponse response = run(multipart(1, 0, "big.png", 500), chain);
		assertEquals(413, response.getStatus());
		assertNull(chain.getRequest());
	}

	@Test
	@DisplayName("파일 1건 크기 초과는 413 이다")
	void fileTooLargeIs413() throws Exception {
		resolver.setMaxUploadSizePerFile(100);
		MockFilterChain chain = new MockFilterChain();
		MockHttpServletResponse response = run(multipart(1, 0, "big.png", 500), chain);
		assertEquals(413, response.getStatus());
		assertNull(chain.getRequest());
	}

	@Test
	@DisplayName("파싱 성공 후 이후 단계에서 발생한 MultipartException 은 바꾸지 않고 그대로 전달한다")
	void downstreamExceptionPropagates() throws Exception {
		MultipartException downstream = new MultipartException("downstream");
		MockFilterChain chain = new MockFilterChain(new HttpServlet() {
			@Override
			protected void service(HttpServletRequest req, HttpServletResponse resp) {
				throw downstream;
			}
		});
		MultipartException thrown = assertThrows(MultipartException.class, () -> run(multipart(1, 0, null, 0), chain));
		assertSame(downstream, thrown);
	}

	@Test
	@DisplayName("multipart 가 아닌 요청은 그대로 통과한다")
	void passesNonMultipart() throws Exception {
		MockFilterChain chain = new MockFilterChain();
		MockHttpServletRequest request = new MockHttpServletRequest("POST", "/cop/bbs/selectBoardList.do");
		request.setParameter("bbsId", "x");
		MockHttpServletResponse response = run(request, chain);
		assertEquals(200, response.getStatus());
		assertSame(request, chain.getRequest());
	}
}
