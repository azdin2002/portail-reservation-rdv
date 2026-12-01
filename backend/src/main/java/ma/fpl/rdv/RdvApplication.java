package ma.fpl.rdv;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import io.swagger.v3.oas.annotations.enums.SecuritySchemeIn;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityScheme;

@SpringBootApplication
@SecurityScheme(name = "AdminSession", type = SecuritySchemeType.APIKEY, in = SecuritySchemeIn.COOKIE,
		paramName = "SESSION", description = "Session administrateur gérée par Spring Security.")
public class RdvApplication {

	public static void main(String[] args) {
		SpringApplication.run(RdvApplication.class, args);
	}

}
