package br.com.locafacil.dashboard;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.locafacil.auth.OwnerPrincipal;

@RestController
class DashboardController {

	private final DashboardService dashboard;

	DashboardController(DashboardService dashboard) {
		this.dashboard = dashboard;
	}

	@GetMapping("/api/v1/dashboard")
	DashboardResponse dashboard(@AuthenticationPrincipal OwnerPrincipal owner) {
		return dashboard.dashboard(owner.id());
	}

}
