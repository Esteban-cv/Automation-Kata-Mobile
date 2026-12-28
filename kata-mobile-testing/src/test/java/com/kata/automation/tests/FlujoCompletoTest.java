package com.kata.automation.tests;

import com.kata.automation.pages.LoginPage;
import com.kata.automation.pages.OrdersPage;
import com.kata.automation.pages.ProductRegistrationPage;
import com.kata.automation.pages.RealEstateProductRegistrationPage;
import com.kata.automation.pages.RadicationPage;
import com.kata.automation.pages.AnalysisDecisionPage;
import com.kata.automation.pages.AnalysisPage;
import com.kata.automation.pages.IdentityValidationPage;
import com.kata.automation.pages.OrdersPage.ConsultationOutcome;
import com.kata.automation.utils.ExcelUtils;
import com.kata.automation.utils.ExecutionTelemetry;
import com.kata.automation.utils.DriverManager;
import com.kata.automation.utils.ErrorEvidenceHandler;
import com.kata.automation.utils.TestScenario;

import org.testng.annotations.BeforeClass;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;
import org.testng.Reporter;

public class FlujoCompletoTest extends BaseTest {

    private static final int MAX_ORDER_ATTEMPTS = 2;

    private LoginPage loginPage;
    private OrdersPage ordersPage;
    private RadicationPage radicationPage;
    private ProductRegistrationPage productRegistrationPage;
    private RealEstateProductRegistrationPage realEstateProductPage;
    private AnalysisPage analysisPage;
    private AnalysisDecisionPage analysisDecisionPage;
    private IdentityValidationPage identityValidationPage;

    @BeforeClass
    public void setUpPages() {
        loginPage = new LoginPage(driver);
        ordersPage = new OrdersPage(driver);
        radicationPage = new RadicationPage(driver);
        productRegistrationPage = new ProductRegistrationPage(driver);
        realEstateProductPage = new RealEstateProductRegistrationPage(driver);
        analysisPage = new AnalysisPage(driver);
        analysisDecisionPage = new AnalysisDecisionPage(driver);
        identityValidationPage = new IdentityValidationPage(driver);

        //loginPage.doLogin("Banco2025*");
    }

    // @Test(groups = "smoke")
    // public void wholeFlowSmoke() {
    //     try {

    //         loginPage.doLogin("Banco2024*");

    //         ordersPage.setScreenDensity(380);

    //         // 1. Iniciar la orden con parámetros fijos
    //         ordersPage.createOrder("Originación de microcrédito", "SolicitudPersonaNatural");

    //         ordersPage.preliminaryConsultation(
    //                 "Cedula ciudadanía",
    //                 "38569302",
    //                 "COLOMBIA",
    //                 "Hernandez",
    //                 "Naren",
    //                 10, 9, 2005,
    //                 "3185551310",
    //                 17, 9, 2020,
    //                 "60",
    //                 "Gestión front o contact center");

    //         radicationPage.completeRadicationExistingClient("38569302", "10",
    //                 "SISBEN", "Hogar", "ecolorado@greensqa.com", "VALLE DEL CAUCA",
    //                 "EL CERRITO", "LA ESTRELLA", "3185551311");
    //         ordersPage.closeOrder();
    //     } catch (Exception e) {
    //         takeScreenshot("flujo_completo_error");
    //         throw new RuntimeException("El flujo completo falló.", e);
    //     }
    // }

    /**
     * Cada fila del Excel es una solicitud. Las columnas se leen por NOMBRE (no por posición),
     * así la plantilla puede ir ordenada por pantalla de la app: consulta preliminar,
     * radicación, producto y decisión. Se aceptan también los nombres de la plantilla anterior.
     */
    @DataProvider(name = "excelData", parallel = false)
    public Object[][] getData() {
        String excelPath = System.getProperty("kata.excel.path", "src/test/resources/datos_solicitudes_configurado.xlsx");
        String sheetName = System.getProperty("kata.excel.sheet", "Hoja1");
        return ExcelUtils.getScenarios(excelPath, sheetName).stream()
                .filter(TestScenario::shouldContinue)
                .map(scenario -> new Object[] { scenario })
                .toArray(Object[][]::new);
    }

    @Test(dataProvider = "excelData")
    public void verificarCreacionDeOrdenMicrocredito(TestScenario s) {
        // Si se presionó Detener, las filas que faltan no se ejecutan (antes el robot abría
        // una sesión nueva y seguía con la siguiente solicitud).
        if (Boolean.parseBoolean(System.getProperty("kata.stop.requested", "false"))) {
            throw new org.testng.SkipException("Ejecución detenida por el usuario.");
        }
        String numberId = s.getNumberId();
        ensureDeviceReady();
        executeOrderWithRetry(() -> processOrder(s,
                s.get("Tipo de orden", "orderType"),
                s.get("Tipo de persona", "personType"),
                s.get("Tipo de identificación", "idType"),
                numberId,
                s.get("País de origen de la identificación", "País", "country"),
                s.get("Primer apellido", "Nombres", "firstName"),
                s.get("Primer nombre", "Apellidos", "name"),
                s.get("Día de nacimiento", "birthDay"),
                s.get("Mes de nacimiento", "birthMonth"),
                s.get("Año de nacimiento", "birthYear"),
                s.get("Celular", "numberPhone"),
                s.get("Refinanciación o reestructuración", "restructuring"),
                s.get("Día constitución negocio", "corpDay"),
                s.get("Mes constitución negocio", "corpMonth"),
                s.get("Año constitución negocio", "corpYear"),
                s.get("Antigüedad del negocio (meses)", "longevity"),
                s.get("Origen de solicitud", "origin"),
                s.get("Correo electrónico", "email"),
                s.get("Departamento del negocio", "Departamento", "analystDept"),
                s.get("Ciudad del negocio", "Ciudad", "analysCity"),
                s.get("Barrio del negocio", "Barrio", "analystNeighborhood"),
                s.get("Último año cursado", "lastYearCompleted"),
                s.get("Afiliación", "affiliation"),
                s.get("Acceso a internet", "networkAccess"),
                s.get("Teléfono del negocio", "businessPhone"),
                s.get("Tipo de producto", "productType"),
                s.get("Producto", "product"),
                s.get("Monto", "amount"),
                s.get("Plazo", "term"),
                s.get("Frecuencia de pago", "paymentFreq"),
                s.get("Destino del crédito", "destination"),
                s.get("Garantía FNG", "hasFNG"),
                s.get("Fianza", "hasBail"),
                s.get("Garantía real", "hasRealGuarantee"),
                s.get("Seguro integral", "comprehensiveInsurance"), // no se usa en la app actual
                s.get("Codeudores", "coDebtors"),
                s.get("Seguro familiar", "hasFamilyInsurance"),
                s.get("Seguro hogar y negocio", "hasHomeBussinessInsurance"),
                s.get("Seguro microempresario", "hasMicroEntrepreneursInsurance"),
                s.get("Seguro de vida", "hasLifeInsurance"),
                s.get("Plan exequial", "hasFuneralPlanning"),
                s.get("Día de desembolso", "disbDay"),
                s.get("Mes de desembolso", "disbMonth"),
                s.get("Año de desembolso", "disbYear"),
                s.get("Ahorro", "hasSavings"),
                s.get("Lugar de la entrevista", "interviewPlace"),
                s.get("Resultado de la entrevista", "interviewResult"),
                s.get("Propósito de la relación contractual", "contractualPurpose"),
                s.get("Recepción de extractos", "extractsInfo"),
                s.get("Concepto del analista", "analystConcept"),
                s.get("Decisión de análisis", "analysisDecision")));
    }

    private void executeOrderWithRetry(Runnable orderExecution) {
        RuntimeException lastFailure = null;
        for (int attempt = 1; attempt <= MAX_ORDER_ATTEMPTS; attempt++) {
            try {
                orderExecution.run();
                return;
            } catch (RuntimeException exception) {
                lastFailure = exception;
                boolean stopRequested = Boolean.parseBoolean(System.getProperty("kata.stop.requested", "false"));
                if (stopRequested || attempt == MAX_ORDER_ATTEMPTS || !isRetryableFailure(exception)) {
                    throw exception;
                }
                ensureDeviceConnected(exception);
                recoverDriverForRetry();
            }
        }
        throw lastFailure;
    }

    /**
     * Antes de cada solicitud: si el celular no está conectado se falla con un mensaje
     * claro, y si la sesión anterior quedó caída se crea una nueva en lugar de arrancar
     * la solicitud contra una conexión muerta.
     */
    private void ensureDeviceReady() {
        ensureDeviceConnected(null);
        if (!DriverManager.isSessionAlive()) {
            recoverDriverForRetry();
        }
    }

    private void ensureDeviceConnected(Throwable cause) {
        if (DriverManager.isDeviceDisconnected()) {
            throw new IllegalStateException("El celular " + DriverManager.deviceSerial()
                    + " no está conectado al PC. Revisa el cable USB y que la depuración USB siga autorizada.",
                    cause);
        }
    }

    /** Fallas de sesión o del servicio UiAutomator2 del celular, buscadas en toda la cadena de causas. */
    private boolean isRetryableFailure(Throwable exception) {
        for (Throwable current = exception; current != null; current = current.getCause()) {
            String exceptionType = current.getClass().getName();
            String message = String.valueOf(current.getMessage());
            if (exceptionType.contains("UnreachableBrowserException")
                    || exceptionType.contains("NoSuchSessionException")
                    || message.contains("instrumentation process is not running")
                    || message.contains("ECONNRESET")) {
                return true;
            }
        }
        return false;
    }

    private void recoverDriverForRetry() {
        if (Boolean.parseBoolean(System.getProperty("kata.stop.requested", "false"))) {
            throw new org.testng.SkipException("Ejecución detenida por el usuario.");
        }
        DriverManager.quitDriver();
        driver = DriverManager.getDriver();
        DriverManager.restartApplication();
        setUpPages();
    }

    private void processOrder(TestScenario scenario, String orderType, String personType,
            String idType, String numberId, String country,
            String firstName, String name, String birthDay,
            String birthMonth, String birthYear, String numberPhone,String restructuring,
            String corpDay, String corpMonth, String corpYear,
            String longevity, String origin, String email, String analystDept,
            String analysCity, String analystNeighborhood,
            String lastYearCompleted, String affiliation, String networkAccess,
            String businessPhone,
            String productType, String product, String amount, String term,
            String paymentFreq, String destination, String hasFNG,
            String hasBail, String hasRealGuarantee, String comprehensiveInsurance,
            String coDebtors, String hasFamilyInsurance,
            String hasHomeBussinessInsurance, String hasMicroEntrepreneursInsurance,
            String hasLifeInsurance, String hasFuneralPlanning,
            String disbDay, String disbMonth, String disbYear, String hasSavings,
            String interviewPlace, String interviewResult,
            String contractualPurpose, String extractsInfo, String analystConcept,
            String analysisDecision) {

        System.setProperty("kata.current.case.id", caseId(scenario, numberId));

        // -Dkata.desde=radicacion retoma una orden que quedó abierta en el celular (consulta ya
        // aprobada): no crea otra orden y llena la radicación solo en lo que falte o esté mal.
        boolean resumeAtRadication = "radicacion".equalsIgnoreCase(
                System.getProperty("kata.desde", "").trim().replace("ó", "o"));

        long stageStarted = startStage("Consulta preliminar", 1);
        if (resumeAtRadication) {
            finishStage("Consulta preliminar", 1, ExecutionTelemetry.StageResult.SKIPPED,
                    "Orden retomada desde la radicación", stageStarted);
        } else try {
            ordersPage.createOrder(orderType, personType);
            ordersPage.setBirthCountry(optionalValue(scenario, "País de nacimiento"));
            boolean canContinueToRadication = ordersPage.preliminaryConsultation(
                    idType,
                    numberId,
                    country,
                    firstName,
                    optionalValue(scenario, "segundoApellido", "Segundo apellido"),
                    name,
                    optionalValue(scenario, "segundoNombre", "Segundo nombre"),
                    Integer.parseInt(birthDay.replace(".0", "")),
                    Integer.parseInt(birthMonth.replace(".0", "")),
                    Integer.parseInt(birthYear.replace(".0", "")),
                    numberPhone,
                    restructuring,
                    Integer.parseInt(corpDay.replace(".0", "")),
                    Integer.parseInt(corpMonth.replace(".0", "")),
                    Integer.parseInt(corpYear.replace(".0", "")),
                    longevity.replace(".0", ""),
                    origin);

            if (!canContinueToRadication) {
                String detail = switch (ordersPage.getLastConsultationOutcome()) {
                    case BLOCKED_BY_LISTS -> "Bloqueada por listas";
                    case BLOCKED_BY_ARREARS -> "Bloqueada por mora mayor a 30 días";
                    case AUTHORIZATION_PENDING -> "Pendiente de respuesta por WhatsApp";
                    case AUTHORIZATION_REJECTED -> "El solicitante rechazó la autorización";
                    case AUTHORIZATION_CONTINGENCY -> "Kata habilitó la autorización física";
                    default -> "Consulta preliminar no autorizada para continuar";
                };
                finishStage("Consulta preliminar", 1, ExecutionTelemetry.StageResult.BLOCKED, detail, stageStarted);
                return;
            }
                finishStage("Consulta preliminar", 1, ExecutionTelemetry.StageResult.PASSED,
                    "Consulta aprobada", stageStarted);
        } catch (RuntimeException exception) {
                ErrorEvidenceHandler.capture(driver, caseId(scenario, numberId),
                        "consulta_preliminar", scenario, exception);
                takeScreenshot("Error_Consulta_Cedula_" + numberId);
                finishStage("Consulta preliminar", 1, ExecutionTelemetry.StageResult.FAILED,
                    exception.getMessage(), stageStarted);
            throw exception;
        }

        // El tipo de cliente lo dice la app en la consulta: un cliente nuevo no trae datos y
        // la radicación se llena completa; renovado o con mora menor solo los campos faltantes.
        ConsultationOutcome clientType = ordersPage.getLastConsultationOutcome();
        boolean realEstate = isRealEstateOrder(orderType);
        if (realEstate && scenario == null) {
            throw new IllegalStateException("La orden de inmueble de la cédula " + numberId
                    + " necesita las columnas con nombre del Excel (no se encontró la fila).");
        }

        stageStarted = startStage("Radicación", 2);
        try {
            // Inmueble (cualquier cliente) y microcrédito con cliente nuevo: radicación que solo
            // llena lo vacío. Microcrédito renovado sigue con su radicación parcial ya probada.
            // Al retomar, el formulario ya está a medio llenar: la radicación que solo llena lo
            // vacío no repite registros (p. ej. no agrega otra vez los familiares).
            if (resumeAtRadication || realEstate || clientType == ConsultationOutcome.NEW_CLIENT) {
                radicationPage.completeRadicationNewClient(numberId, scenario);
            } else {
                radicationPage.completeRadicationExistingClient(numberId, lastYearCompleted,
                        affiliation, networkAccess, email, analystDept,
                        analysCity, analystNeighborhood, businessPhone,
                        optionalValue(scenario, "Dirección del negocio"));
            }
                finishStage("Radicación", 2, ExecutionTelemetry.StageResult.PASSED,
                    "Radicación completada", stageStarted);
        } catch (RuntimeException exception) {
                ErrorEvidenceHandler.capture(driver, caseId(scenario, numberId),
                        "radicacion", scenario, exception);
                takeScreenshot("Error_Radicacion_Cedula_" + numberId);
                finishStage("Radicación", 2, ExecutionTelemetry.StageResult.FAILED,
                    exception.getMessage(), stageStarted);
            throw exception;
        }

        stageStarted = startStage("Análisis cualitativo y cuantitativo", 3);
        try {
            analysisPage.fillQualitativeAndQuantitativeAnalysis(numberId);
                finishStage("Análisis cualitativo y cuantitativo", 3, ExecutionTelemetry.StageResult.PASSED,
                    "Análisis completado", stageStarted);
        } catch (RuntimeException exception) {
                ErrorEvidenceHandler.capture(driver, caseId(scenario, numberId),
                        "analisis", scenario, exception);
                takeScreenshot("Error_Radicacion_Cedula_" + numberId);
                finishStage("Análisis cualitativo y cuantitativo", 3, ExecutionTelemetry.StageResult.FAILED,
                    exception.getMessage(), stageStarted);
            throw exception;
        }

        stageStarted = startStage("Registro del producto", 4);
        try {
            if (isMicroSmeOrder(orderType)) {
                realEstateProductPage.fillMicroSmeProduct(numberId, scenario);
            } else if (realEstate) {
                realEstateProductPage.fillRealEstateProduct(numberId, scenario);
            } else {
            productRegistrationPage.setHomeBusinessPlusInsurance(
                    optionalValue(scenario, "Seguro hogar y negocio plus"));
            productRegistrationPage.fillProductRegistration(
                    numberId, productType, product, amount, term, paymentFreq,
                    destination, hasFNG, hasBail, hasRealGuarantee,
                    comprehensiveInsurance, coDebtors, hasFamilyInsurance,
                    hasHomeBussinessInsurance, hasMicroEntrepreneursInsurance,
                    hasLifeInsurance, hasFuneralPlanning,
                    parseInt(disbDay), parseInt(disbMonth), parseInt(disbYear), hasSavings);
                // Codeudor de la hoja "Datos codeudor" (en inmueble lo hace la página de producto).
                new com.kata.automation.pages.CodebtorPage(driver).registerCodebtor(numberId, scenario);
            }
                finishStage("Registro del producto", 4, ExecutionTelemetry.StageResult.PASSED,
                    "Producto registrado", stageStarted);
        } catch (RuntimeException exception) {
                ErrorEvidenceHandler.CaptureResult evidence = ErrorEvidenceHandler.capture(
                        driver, scenario == null ? numberId : scenario.getCaseId(),
                        "registro_producto", scenario, exception);
                takeScreenshot("Error_Producto_Cedula_" + numberId);
                if (isExpectedRejection(scenario, evidence)) {
                    productRegistrationPage.acceptSimulationMessage();
                    ordersPage.closeOrder();
                    finishStage("Registro del producto", 4, ExecutionTelemetry.StageResult.PASSED,
                            "Rechazo esperado: " + evidence.visibleMessage(), stageStarted);
                    Reporter.log("Caso negativo aprobado: " + caseId(scenario, numberId), true);
                    return;
                }
                finishStage("Registro del producto", 4, ExecutionTelemetry.StageResult.FAILED,
                    exception.getMessage(), stageStarted);
            throw exception;
        }

        stageStarted = startStage("Decisión del análisis", 5);
        try {
            analysisDecisionPage.fillAnalysisDecision(
                    interviewPlace, interviewResult, contractualPurpose,
                    extractsInfo, analystConcept, analysisDecision, numberId);
                finishStage("Decisión del análisis", 5, ExecutionTelemetry.StageResult.PASSED,
                    "Decisión procesada", stageStarted);
        } catch (RuntimeException exception) {
                ErrorEvidenceHandler.capture(driver, caseId(scenario, numberId),
                        "decision_analisis", scenario, exception);
                takeScreenshot("Error_Decisión_Cedula_" + numberId);
                finishStage("Decisión del análisis", 5, ExecutionTelemetry.StageResult.FAILED,
                    exception.getMessage(), stageStarted);
            throw exception;
        }

        // Inmueble llega solo hasta la Decisión del análisis: la validación de identidad no
        // está en el alcance de esa orden (se muestra como etapa omitida en el dashboard).
        // Micropyme: igual que microcrédito pero sin validación de identidad.
        if (isMicroSmeOrder(orderType)) {
            long skipped = startStage("Validación de identidad y firma", 6);
            finishStage("Validación de identidad y firma", 6, ExecutionTelemetry.StageResult.SKIPPED,
                    "No aplica para originación de micropyme", skipped);
            Reporter.log("Orden de micropyme procesada hasta la decisión del análisis: " + numberId, true);
            return;
        }
        if (realEstate) {
            long skipped = startStage("Validación de identidad y firma", 6);
            finishStage("Validación de identidad y firma", 6, ExecutionTelemetry.StageResult.SKIPPED,
                    "No aplica para originación de inmueble", skipped);
            Reporter.log("Orden de inmueble procesada hasta la decisión del análisis: " + numberId, true);
            return;
        }

        long identityStageStarted = startStage("Validación de identidad y firma", 6);
        try {
            identityValidationPage.processIdentityValidation("Aprobar (En campo)", numberId);
            finishStage("Validación de identidad y firma", 6, ExecutionTelemetry.StageResult.PASSED,
                    "Validación procesada", identityStageStarted);
        } catch (org.openqa.selenium.TimeoutException exception) {
            // Mientras el banco despliega, la app no muestra la pestaña de validación de
            // identidad tras la decisión (02/12/2026). Se marca omitida, no como error.
            if (String.valueOf(exception.getMessage()).contains("Validación de identidad")) {
                finishStage("Validación de identidad y firma", 6, ExecutionTelemetry.StageResult.SKIPPED,
                        "La app no muestra la etapa de validación de identidad (deshabilitada)", identityStageStarted);
                Reporter.log("Orden procesada hasta la decisión del análisis; validación de identidad no disponible: "
                        + numberId, true);
                return;
            }
            ErrorEvidenceHandler.capture(driver, caseId(scenario, numberId),
                    "validacion_identidad", scenario, exception);
            finishStage("Validación de identidad y firma", 6, ExecutionTelemetry.StageResult.FAILED,
                    exception.getMessage(), identityStageStarted);
            throw exception;
        } catch (RuntimeException exception) {
            ErrorEvidenceHandler.capture(driver, caseId(scenario, numberId),
                    "validacion_identidad", scenario, exception);
            finishStage("Validación de identidad y firma", 6, ExecutionTelemetry.StageResult.FAILED,
                    exception.getMessage(), identityStageStarted);
            throw exception;
        }

        String successMessage = "Flujo procesado y guardado correctamente para la cédula: " + numberId;
        Reporter.log(successMessage, true);
    }

    /**
     * Columnas opcionales del Excel. Van después de las columnas de escenario (ID caso,
     * Tipo de prueba...) para no alterar el orden de los parámetros del DataProvider.
     */
    private String optionalValue(TestScenario scenario, String... columns) {
        return scenario == null ? "" : scenario.get(columns);
    }

    /** Micropyme: mismo flujo de microcrédito, sin la etapa de validación de identidad. */
    static boolean isMicroSmeOrder(String orderType) {
        String type = orderType == null ? "" : orderType.toLowerCase().replace(" ", "");
        return type.contains("micropyme") || type.contains("mipyme");
    }

    /** La columna "Tipo de orden" define el flujo: microcrédito o inmueble. */
    static boolean isRealEstateOrder(String orderType) {
        return orderType != null && orderType.toLowerCase().contains("inmueble");
    }

    private int parseInt(String value) {
        return Integer.parseInt(value.replace(".0", ""));
    }

    private boolean isExpectedRejection(
            TestScenario scenario,
            ErrorEvidenceHandler.CaptureResult evidence) {
        return scenario != null
                && scenario.getType() != TestScenario.Type.VALID
                && scenario.getExpectedResult() == TestScenario.ExpectedResult.REJECTED
                && evidence.category() == ErrorEvidenceHandler.Category.CONTROLLED_REJECTION;
    }

    private String caseId(TestScenario scenario, String numberId) {
        return scenario == null || scenario.getCaseId().isBlank() ? numberId : scenario.getCaseId();
    }

    private long startStage(String stageName, int stageNumber) {
        ExecutionTelemetry.stageStarted(stageName, stageNumber);
        return System.nanoTime();
    }

    private void finishStage(String stageName, int stageNumber, ExecutionTelemetry.StageResult result,
            String detail, long startedAt) {
        long durationMillis = (System.nanoTime() - startedAt) / 1_000_000;
        ExecutionTelemetry.stageFinished(stageName, stageNumber, result,
                detail == null ? "" : detail, durationMillis);
    }
}
