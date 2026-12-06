package lt.gameshelf.service;

import lt.gameshelf.api.ApiException;
import lt.gameshelf.storage.GameRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

@Service
public class TenantAccessService {
    private final GameRepository repo;
    public TenantAccessService(GameRepository repo) { this.repo = repo; }

    public void requireMember(long tenant, Authentication auth) {
        if (!repo.userBelongsToTenant(auth.getName(), tenant)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "TENANT_FORBIDDEN", "Neturite prieigos prie šios parduotuvės");
        }
    }

    public void requireAdmin(long tenant, Authentication auth) {
        requireMember(tenant, auth);
        if (!repo.isTenantAdmin(auth.getName(), tenant)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ROLE_FORBIDDEN", "Šiam veiksmui reikia parduotuvės administratoriaus rolės");
        }
    }
}
