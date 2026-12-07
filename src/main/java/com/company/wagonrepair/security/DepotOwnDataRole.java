package com.company.wagonrepair.security;

import com.company.wagonrepair.entity.DocumentPacket;
import com.company.wagonrepair.entity.Repair;
import com.company.wagonrepair.entity.RepairClaim;
import com.company.wagonrepair.entity.TechClaim;
import com.company.wagonrepair.entity.TechClaimFile;
import io.jmix.security.role.annotation.JpqlRowLevelPolicy;
import io.jmix.security.role.annotation.RowLevelRole;

/**
 * Сотрудник депо видит только данные своего депо (User.depot).
 */
@RowLevelRole(name = "Только своё депо", code = DepotOwnDataRole.CODE)
public interface DepotOwnDataRole {

    String CODE = "depot-own-data";

    String OWN_DEPOT = "(select u.depot.id from wr_User u where u.id = :current_user_id)";

    // депо - исполнитель исходного или повторного ремонта претензии
    String OWN_TECH_CLAIM = "({E}.originalRepair.depot.id in " + OWN_DEPOT
            + " or {E}.repeatedRepair.depot.id in " + OWN_DEPOT + ")";

    @JpqlRowLevelPolicy(entityClass = RepairClaim.class, where = "{E}.depot.id in " + OWN_DEPOT)
    void repairClaim();

    @JpqlRowLevelPolicy(entityClass = Repair.class, where = "{E}.depot.id in " + OWN_DEPOT)
    void repair();

    @JpqlRowLevelPolicy(entityClass = DocumentPacket.class, where = "{E}.repair.depot.id in " + OWN_DEPOT)
    void documentPacket();

    // претензии, где депо - исполнитель исходного или повторного ремонта
    @JpqlRowLevelPolicy(entityClass = TechClaim.class, where = OWN_TECH_CLAIM)
    void techClaim();

    @JpqlRowLevelPolicy(entityClass = TechClaimFile.class,
            where = "{E}.techClaim.originalRepair.depot.id in " + OWN_DEPOT
                    + " or {E}.techClaim.repeatedRepair.depot.id in " + OWN_DEPOT)
    void techClaimFile();

    // Документы WebDAV ограничением по строкам не закрыть (проверено на 3.1.1): политика на
    // WebdavDocument попадает в запросы дополнения к версиям и протокол падает с 500, политика на
    // WebdavDocumentVersion протокол не останавливает. Поэтому у роли депо прав на сущности
    // WebDAV нет вовсе: строки файлов своих претензий депо видит, содержимое не открывает.


}
