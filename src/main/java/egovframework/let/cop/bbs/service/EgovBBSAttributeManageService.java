package egovframework.let.cop.bbs.service;

import java.util.List;
import java.util.Map;

/**
 * 게시판 속성관리를 위한 서비스 인터페이스 클래스
 *
 * <pre>
 * 2009.03.12 이삼섭 최초 생성
 * 2026.09.01 이백행 [2026년 컨트리뷰션] 불필요한 예외 제거
 * </pre>
 *
 * @author 공통 서비스 개발팀 이삼섭
 * @since 2009.03.12
 */
public interface EgovBBSAttributeManageService {

	/**
	 * 등록된 게시판 속성정보를 삭제한다.
	 */
	public void deleteBBSMasterInf(BoardMaster boardMaster);

	/**
	 * 신규 게시판 속성정보를 생성한다.
	 */
	public String insertBBSMastetInf(BoardMaster boardMaster);

	/**
	 * 유효한 게시판 마스터 정보를 호출한다.
	 */
	public List<BoardMasterVO> selectAllBBSMasteInf(BoardMasterVO vo);

	/**
	 * 커뮤니티, 동호회에서 사용중인 게시판 속성 정보의 목록을 전체조회 한다.
	 */
	public List<BoardMasterVO> selectAllBdMstrByTrget(BoardMasterVO vo);

	/**
	 * 게시판 속성정보 한 건을 상세조회한다.
	 */
	public BoardMasterVO selectBBSMasterInf(BoardMaster searchVO);

	/**
	 * 게시판 속성 정보의 목록을 조회 한다.
	 */
	public Map<String, Object> selectBBSMasterInfs(BoardMasterVO searchVO);

	/**
	 * 사용중인 게시판 속성 정보의 목록을 조회 한다.
	 */
	public Map<String, Object> selectBdMstrListByTrget(BoardMasterVO vo);

	/**
	 * 사용중이지 않은 게시판 속성 정보의 목록을 조회 한다.
	 */
	public Map<String, Object> selectNotUsedBdMstrList(BoardMasterVO vo);

	/**
	 * 게시판 속성정보를 수정한다.
	 */
	public void updateBBSMasterInf(BoardMaster boardMaster);

	/**
	 * 템플릿의 유효여부를 점검한다.
	 */
	public void validateTemplate(BoardMasterVO searchVO);

}