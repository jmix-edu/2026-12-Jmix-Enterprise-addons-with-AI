package com.company.wagonrepair.security;

import com.company.wagonrepair.entity.DocumentPacket;
import com.company.wagonrepair.entity.Repair;
import com.company.wagonrepair.entity.RepairClaim;
import com.company.wagonrepair.entity.TechClaim;
import io.jmix.security.role.annotation.JpqlRowLevelPolicy;
import io.jmix.security.role.annotation.RowLevelRole;

/**
 * Сотрудник депо видит только данные своего депо (User.depot).
 */
@RowLevelRole(name = "Только своё депо", code = DepotOwnDataRole.CODE)
public interface DepotOwnDataRole {

    String CODE = "depot-own-data";

    String OWN_DEPOT = "(select u.depot.id from wr_User u where u.id = :current_user_id)";

    @JpqlRowLevelPolicy(entityClass = RepairClaim.class, where = "{E}.depot.id in " + OWN_DEPOT)
    void repairClaim();

    @JpqlRowLevelPolicy(entityClass = Repair.class, where = "{E}.depot.id in " + OWN_DEPOT)
    void repair();

    @JpqlRowLevelPolicy(entityClass = DocumentPacket.class, where = "{E}.repair.depot.id in " + OWN_DEPOT)
    void documentPacket();

    // претензии, где депо - исполнитель исходного или повторного ремонта
    @JpqlRowLevelPolicy(entityClass = TechClaim.class,
            where = "{E}.originalRepair.depot.id in " + OWN_DEPOT + " or {E}.repeatedRepair.depot.id in " + OWN_DEPOT)
    void techClaim();
}
