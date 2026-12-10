package com.company.wagonrepair.networkstation;

import com.company.wagonrepair.WagonRepairApplication;
import com.company.wagonrepair.demo.NetworkStationImporter;
import com.company.wagonrepair.entity.NetworkStation;
import com.company.wagonrepair.view.networkstation.NetworkStationMapView;
import io.jmix.core.DataManager;
import io.jmix.core.UnconstrainedDataManager;
import io.jmix.flowui.model.CollectionContainer;
import io.jmix.flowui.view.ViewControllerUtils;
import io.jmix.tabbedmode.ViewBuilders;
import io.jmix.tabbedmode.testassist.TabbedModeTestAssistConfiguration;
import io.jmix.tabbedmode.testassist.UiTest;
import io.jmix.tabbedmode.testassist.UiTestUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.context.ActiveProfiles;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Справочник станций сети: импорт CSV, сам файл справочника и экран карты в трёх режимах.
 */
@UiTest
@SpringBootTest(classes = {WagonRepairApplication.class, TabbedModeTestAssistConfiguration.class})
@ActiveProfiles("test")
public class NetworkStationTest {

    private static final String SAMPLE = """
            code;name;railroad;operations;latitude;longitude
            900001;Тестовая-1;Московская;О;55.75;37.62
            900002;Тестовая-2;Октябрьская;§ 3;59.93;30.36
            900003;Тестовая без координат;Северная;;;
            """;

    @Autowired
    NetworkStationImporter importer;
    @Autowired
    DataManager dataManager;
    @Autowired
    UnconstrainedDataManager unconstrainedDataManager;
    @Autowired
    ViewBuilders viewBuilders;

    @Test
    void importReadsCodesAndCoordinates() throws Exception {
        int count = importer.importFrom(new StringReader(SAMPLE));
        assertThat(count).isEqualTo(3);

        NetworkStation first = dataManager.load(NetworkStation.class)
                .query("select e from wr_NetworkStation e where e.code = '900001'").one();
        assertThat(first.getName()).isEqualTo("Тестовая-1");
        assertThat(first.getLocation().getX()).isEqualTo(37.62);
        assertThat(first.getLocation().getY()).isEqualTo(55.75);

        NetworkStation noCoords = dataManager.load(NetworkStation.class)
                .query("select e from wr_NetworkStation e where e.code = '900003'").one();
        assertThat(noCoords.getLocation()).isNull();
        assertThat(noCoords.getOperations()).isNull();
    }

    @Test
    void bundledFileIsWellFormed() throws Exception {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                new ClassPathResource("com/company/wagonrepair/data/network-stations.csv").getInputStream(),
                StandardCharsets.UTF_8))) {
            List<String> lines = reader.lines().skip(1).toList();
            assertThat(lines).hasSizeGreaterThan(10_000);
            assertThat(lines).allSatisfy(line -> {
                assertThat(line.split(";", -1)).hasSize(6);
                assertThat(line.split(";", -1)[0]).matches("\\d{6}");
            });
            long withCoords = lines.stream().filter(l -> !l.endsWith(";;")).count();
            assertThat(withCoords).isGreaterThan(lines.size() * 7L / 10);
        }
    }

    @Test
    void mapShowsStationsInEveryMode() throws Exception {
        importer.importFrom(new StringReader(SAMPLE));
        viewBuilders.view(UiTestUtils.getCurrentView(), NetworkStationMapView.class).open();
        NetworkStationMapView view = UiTestUtils.getCurrentView();

        CollectionContainer<NetworkStation> stationsDc =
                ViewControllerUtils.getViewData(view).getContainer("stationsDc");
        // в карту попадают только станции с координатами
        assertThat(stationsDc.getItems()).extracting(NetworkStation::getCode)
                .contains("900001", "900002")
                .doesNotContain("900003");

        for (NetworkStationMapView.Mode mode : NetworkStationMapView.Mode.values()) {
            view.showMode(mode);
        }
    }

    @AfterEach
    void tearDown() {
        unconstrainedDataManager.load(NetworkStation.class)
                .query("select e from wr_NetworkStation e where e.code like '9000%'")
                .list()
                .forEach(unconstrainedDataManager::remove);
    }
}
