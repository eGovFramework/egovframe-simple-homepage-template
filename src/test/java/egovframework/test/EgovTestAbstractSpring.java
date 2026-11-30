package egovframework.test;

import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.ImportResource;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.transaction.annotation.Transactional;

/**
 * Spring 테스트
 * 
 * @author 이백행
 * @since 2024-09-21
 */

// 다른 DB: oracle, altibase, tibero, cubrid, maria, postgres, goldilocks
@ActiveProfiles({ "mysql", "dummy" })

@ExtendWith(SpringExtension.class)
@TestMethodOrder(MethodOrderer.MethodName.class)

@Transactional

@Configuration

@ImportResource({

		"classpath*:egovframework/spring/com/context-*.xml",

		"classpath*:egovframework/spring/com/test-context-egovuserdetailshelper.xml",

})

public class EgovTestAbstractSpring {

}