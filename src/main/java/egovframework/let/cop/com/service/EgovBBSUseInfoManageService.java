package egovframework.let.cop.com.service;

import java.util.Map;


/**
 * 게시판 이용정보를 관리하기 위한 서비스 인터페이스 클래스
 *
 * <pre>
 * 2009.04.02 이삼섭 최초 생성
 * 2026.09.01 이백행 [2026년 컨트리뷰션] 불필요한 예외 제거
 * </pre>
 *
 * @author 공통서비스개발팀 이삼섭
 * @since 2009.04.02
 */
public interface EgovBBSUseInfoManageService {

    /**
     * 게시판 사용 정보를 삭제한다.
     */
    public int deleteBBSUseInf(BoardUseInf bdUseInf);

    /**
     * 커뮤니티에 사용되는 게시판 사용정보를 삭제한다.
     */
    public void deleteBBSUseInfByCmmnty(BoardUseInfVO bdUseVO);

    /**
     * 동호회에 사용되는 게시판 사용정보를 삭제한다.
     */
    public void deleteBBSUseInfByClub(BoardUseInfVO bdUseVO);

    /**
     * 커뮤니티에 사용되는 모든 게시판 사용정보를 삭제한다.
     */
    public int deleteAllBBSUseInfByCmmnty(BoardUseInfVO bdUseVO);

    /**
     * 동호회에 사용되는 모든 게시판 사용정보를 삭제한다.
     */
    public int deleteAllBBSUseInfByClub(BoardUseInfVO bdUseVO);

    /**
     * 게시판 사용정보를 등록한다.
     */
    public int insertBBSUseInf(BoardUseInf bdUseInf);

    /**
     * 게시판 사용정보 목록을 조회한다.
     */
    public Map<String, Object> selectBBSUseInfs(BoardUseInfVO bdUseVO);

    /**
     * 게시판 사용정보를 수정한다.
     */
    public int updateBBSUseInf(BoardUseInf bdUseInf);

    /**
     * 게시판 사용정보에 대한 상세정보를 조회한다.
     */
    public BoardUseInfVO selectBBSUseInf(BoardUseInfVO bdUseVO);

    /**
     * 게시판에 대한 사용정보를 삭제한다.
     */
    public int deleteBBSUseInfByBoardId(BoardUseInf bdUseInf);

}
