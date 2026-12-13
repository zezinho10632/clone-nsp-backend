package com.nsp.dashboard

import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.boot.autoconfigure.EnableAutoConfiguration
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Profile
import org.springframework.test.context.ActiveProfiles
import org.springframework.context.annotation.Import
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import tools.jackson.databind.ObjectMapper
import java.nio.file.Path
import java.nio.file.Files
import kotlin.test.*

/** Contrato HTTP real via springdoc/MockMvc; mocks apenas dos casos de uso, nenhuma persistência necessária. */
@SpringBootTest(classes = [OpenApiContractConfiguration::class])
@ActiveProfiles("openapi-contract")
@AutoConfigureMockMvc(addFilters = false)
@MockitoBean(types = [
    com.nsp.dashboard.identity.usecase.query.ListAccessScreensQuery::class,
    com.nsp.dashboard.identity.usecase.query.GetRoleScreenAccessQuery::class,
    com.nsp.dashboard.identity.usecase.query.GetUserScreenAccessQuery::class,
    com.nsp.dashboard.identity.usecase.query.GetMyScreenAccessQuery::class,
    com.nsp.dashboard.identity.usecase.command.SetRoleScreenAccessUseCase::class,
    com.nsp.dashboard.identity.usecase.command.SetUserScreenAccessUseCase::class,
    com.nsp.dashboard.xray.usecase.command.CreateXrayRunUseCase::class,
    com.nsp.dashboard.xray.usecase.command.WriteXrayReadingUseCase::class,
    com.nsp.dashboard.xray.usecase.command.TreatXrayFindingUseCase::class,
    com.nsp.dashboard.xray.usecase.command.UnifyXrayFindingUseCase::class,
    com.nsp.dashboard.monitoring.usecase.query.PreviewMonitoringImportQuery::class,
    com.nsp.dashboard.monitoring.usecase.command.ImportMonitoringWorkbookUseCase::class,
    com.nsp.dashboard.assistant.usecase.query.AskAssistantQuery::class,
    com.nsp.dashboard.birth.usecase.command.ExportBirthMonthUseCase::class,
    com.nsp.dashboard.surgery.usecase.command.ExportSurgeryMonthUseCase::class,
    com.nsp.dashboard.surgery.usecase.command.ImportSurgeryWorkbookUseCase::class,
    com.nsp.dashboard.surgery.usecase.query.GetSurgeryCatalogQuery::class,
    com.nsp.dashboard.surgery.usecase.query.ListSurgeryChecklistsQuery::class,
    com.nsp.dashboard.surgery.usecase.query.GetSurgeryChecklistQuery::class,
    com.nsp.dashboard.surgery.usecase.command.SaveSurgeryChecklistUseCase::class,
    com.nsp.dashboard.surgery.usecase.query.GetSurgeryStatsQuery::class,
    com.nsp.dashboard.birth.usecase.query.GetBirthCatalogQuery::class,
    com.nsp.dashboard.birth.usecase.query.ListBirthChecklistsQuery::class,
    com.nsp.dashboard.birth.usecase.query.GetBirthChecklistQuery::class,
    com.nsp.dashboard.birth.usecase.command.SaveBirthChecklistUseCase::class,
    com.nsp.dashboard.birth.usecase.query.GetBirthStatsQuery::class,
    com.nsp.dashboard.birth.usecase.command.ImportBirthWorkbookUseCase::class,
    com.nsp.dashboard.surgery.usecase.query.ListSurgeryImportBatchesQuery::class,
    com.nsp.dashboard.surgery.usecase.command.UndoSurgeryImportBatchUseCase::class,
    com.nsp.dashboard.surgery.usecase.query.ListSurgeryColumnAliasesQuery::class,
    com.nsp.dashboard.surgery.usecase.command.ForgetSurgeryColumnAliasUseCase::class,
    com.nsp.dashboard.surgery.usecase.query.CheckSurgeryMonthDeletionQuery::class,
    com.nsp.dashboard.surgery.usecase.command.DeleteSurgeryMonthUseCase::class,
    com.nsp.dashboard.surgery.usecase.command.DeleteSurgeryChecklistUseCase::class,
    com.nsp.dashboard.birth.usecase.query.ListBirthImportBatchesQuery::class,
    com.nsp.dashboard.birth.usecase.command.UndoBirthImportBatchUseCase::class,
    com.nsp.dashboard.birth.usecase.query.ListBirthColumnAliasesQuery::class,
    com.nsp.dashboard.birth.usecase.command.ForgetBirthColumnAliasUseCase::class,
    com.nsp.dashboard.birth.usecase.query.CheckBirthMonthDeletionQuery::class,
    com.nsp.dashboard.birth.usecase.command.DeleteBirthMonthUseCase::class,
    com.nsp.dashboard.reporting.usecase.command.ExportLaunchMonthUseCase::class,
    com.nsp.dashboard.xray.usecase.command.RegisterXrayReportUseCase::class,
    com.nsp.dashboard.xray.usecase.query.GetXrayRunQuery::class,
    com.nsp.dashboard.xray.usecase.query.ListXrayRunsQuery::class,
    com.nsp.dashboard.xray.usecase.query.GetXrayFindingQuery::class,
    com.nsp.dashboard.xray.usecase.query.ListXrayHistoryQuery::class,
    com.nsp.dashboard.reporting.usecase.command.WriteReportAnalysisUseCase::class,
    com.nsp.dashboard.monitoring.usecase.command.SaveMonitoringEntryUseCase::class,
    com.nsp.dashboard.monitoring.usecase.command.DeleteMonitoringEntryUseCase::class,
    com.nsp.dashboard.monitoring.usecase.command.SendMonitoringUnitUseCase::class,
    com.nsp.dashboard.monitoring.usecase.command.ApproveMonitoringUnitUseCase::class,
    com.nsp.dashboard.monitoring.usecase.command.ChooseMonitoringIndicatorUseCase::class,
    com.nsp.dashboard.monitoring.usecase.command.GenerateMonitoringExportUseCase::class,
    com.nsp.dashboard.monitoring.usecase.command.SaveMonitoringFieldsUseCase::class,
    com.nsp.dashboard.monitoring.usecase.command.SaveMonitoringDistributionUseCase::class,
    com.nsp.dashboard.monitoring.usecase.command.DeleteMonitoringDistributionUseCase::class,
    com.nsp.dashboard.monitoring.usecase.command.CopyMonitoringDistributionUseCase::class,
    com.nsp.dashboard.monitoring.usecase.query.GetMyMonitoringQuery::class,
    com.nsp.dashboard.monitoring.usecase.query.GetMonitoringEntriesQuery::class,
    com.nsp.dashboard.monitoring.usecase.query.GetMonitoringPanelQuery::class,
    com.nsp.dashboard.monitoring.usecase.query.GetMonitoringOfflineUsageQuery::class,
    com.nsp.dashboard.monitoring.usecase.query.GetMonitoringFieldsQuery::class,
    com.nsp.dashboard.monitoring.usecase.query.ListMonitoringSectorRulesQuery::class,
    com.nsp.dashboard.monitoring.usecase.command.SetMonitoringSectorRuleUseCase::class,
    com.nsp.dashboard.monitoring.usecase.query.GetMonitoringDistributionQuery::class,
    com.nsp.dashboard.monitoring.usecase.query.ListMonitoringImportBatchesQuery::class,
    com.nsp.dashboard.monitoring.usecase.command.UndoMonitoringImportBatchUseCase::class,
    com.nsp.dashboard.monitoring.usecase.query.ListMonitoringColumnAliasesQuery::class,
    com.nsp.dashboard.monitoring.usecase.command.ForgetMonitoringColumnAliasUseCase::class,
    com.nsp.dashboard.assistant.usecase.command.SendSupportRequestUseCase::class,
    com.nsp.dashboard.assistant.usecase.command.ResolveSupportRequestUseCase::class,
    com.nsp.dashboard.assistant.usecase.command.ListSupportRequestsQuery::class,
    com.nsp.dashboard.files.usecase.query.ListDataImportBatchesQuery::class,
    com.nsp.dashboard.files.usecase.command.UndoDataImportBatchUseCase::class,
    com.nsp.dashboard.reporting.usecase.query.GetDashboardGoalsQuery::class,
    com.nsp.dashboard.reporting.usecase.command.SetDashboardGoalUseCase::class,
    com.nsp.dashboard.reporting.usecase.query.GetNumberOriginQuery::class,

    com.nsp.dashboard.audit.usecase.query.ListAuditLogsQuery::class,
    com.nsp.dashboard.audit.usecase.query.GetLastEditQuery::class,
    com.nsp.dashboard.files.usecase.command.ImportSpreadsheetUseCase::class,
    com.nsp.dashboard.files.usecase.port.SpreadsheetReaderPort::class,
    com.nsp.dashboard.files.usecase.query.PreviewSpreadsheetImportQuery::class,
    com.nsp.dashboard.files.usecase.query.PreviewNotificationListQuery::class,
    com.nsp.dashboard.files.usecase.command.ImportNotificationListUseCase::class,
    com.nsp.dashboard.identity.usecase.command.AuthenticateUserUseCase::class,
    com.nsp.dashboard.identity.usecase.command.ChangePasswordUseCase::class,
    com.nsp.dashboard.identity.usecase.command.CreateUserUseCase::class,
    com.nsp.dashboard.identity.usecase.command.DeactivateUserUseCase::class,
    com.nsp.dashboard.identity.usecase.command.GrantRolePermissionUseCase::class,
    com.nsp.dashboard.identity.usecase.command.RefreshTokenUseCase::class,
    com.nsp.dashboard.identity.usecase.command.SignOutUseCase::class,
    com.nsp.dashboard.identity.usecase.command.RevokeOwnSessionUseCase::class,
    com.nsp.dashboard.identity.usecase.command.RevokeOtherOwnSessionsUseCase::class,
    com.nsp.dashboard.identity.usecase.command.RevokeSessionUseCase::class,
    com.nsp.dashboard.identity.usecase.command.RevokeUserSessionsUseCase::class,
    com.nsp.dashboard.identity.usecase.query.ListMySessionsQuery::class,
    com.nsp.dashboard.identity.usecase.query.ListSessionsQuery::class,
    com.nsp.dashboard.identity.usecase.command.RevokeRolePermissionUseCase::class,
    com.nsp.dashboard.identity.usecase.command.UpdateUserUseCase::class,
    com.nsp.dashboard.identity.usecase.query.GetCurrentUserQuery::class,
    com.nsp.dashboard.identity.usecase.query.GetUserQuery::class,
    com.nsp.dashboard.identity.usecase.query.ListPermissionsQuery::class,
    com.nsp.dashboard.identity.usecase.query.ListRolePermissionsQuery::class,
    com.nsp.dashboard.identity.usecase.query.ListRolesQuery::class,
    com.nsp.dashboard.identity.usecase.query.ListUsersQuery::class,
    com.nsp.dashboard.indicators.usecase.command.CreateIndicatorUseCase::class,
    com.nsp.dashboard.indicators.usecase.command.DeleteComplianceIndicatorUseCase::class,
    com.nsp.dashboard.indicators.usecase.command.UpdateComplianceIndicatorUseCase::class,
    com.nsp.dashboard.indicators.usecase.command.UpdateFallRiskAssessmentUseCase::class,
    com.nsp.dashboard.indicators.usecase.command.UpdatePressureInjuryRiskAssessmentUseCase::class,
    com.nsp.dashboard.indicators.usecase.command.UpsertIndicatorBatchUseCase::class,
    com.nsp.dashboard.indicators.usecase.query.GetIndicatorQuery::class,
    com.nsp.dashboard.indicators.usecase.query.ListRiskSumIssuesQuery::class,
    com.nsp.dashboard.notifications.adapter.rest.NotificationMapper::class,
    com.nsp.dashboard.notifications.usecase.command.CreateNotificationUseCase::class,
    com.nsp.dashboard.notifications.usecase.command.DeleteNotificationUseCase::class,
    com.nsp.dashboard.notifications.usecase.command.UpdateNotificationUseCase::class,
    com.nsp.dashboard.notifications.usecase.command.UpsertNotificationBatchUseCase::class,
    com.nsp.dashboard.notifications.usecase.query.GetNotificationQuery::class,
    com.nsp.dashboard.notifications.usecase.query.ReadAdverseEventReportQuery::class,
    com.nsp.dashboard.organization.usecase.command.CreateClassificationUseCase::class,
    com.nsp.dashboard.organization.usecase.command.CreatePeriodsUseCase::class,
    com.nsp.dashboard.organization.usecase.command.CreateProfessionalCategoryUseCase::class,
    com.nsp.dashboard.organization.usecase.command.CreateSectorUseCase::class,
    com.nsp.dashboard.organization.usecase.command.DeleteClassificationUseCase::class,
    com.nsp.dashboard.organization.usecase.command.DeleteProfessionalCategoryUseCase::class,
    com.nsp.dashboard.organization.usecase.command.DeleteSectorUseCase::class,
    com.nsp.dashboard.organization.usecase.command.UpdateClassificationUseCase::class,
    com.nsp.dashboard.organization.usecase.command.UpdatePeriodStatusUseCase::class,
    com.nsp.dashboard.organization.usecase.command.UpdateProfessionalCategoryUseCase::class,
    com.nsp.dashboard.organization.usecase.command.UpdateSectorUseCase::class,
    com.nsp.dashboard.organization.usecase.query.GetClassificationQuery::class,
    com.nsp.dashboard.organization.usecase.query.GetPeriodQuery::class,
    com.nsp.dashboard.organization.usecase.query.GetProfessionalCategoryQuery::class,
    com.nsp.dashboard.organization.usecase.query.GetSectorQuery::class,
    com.nsp.dashboard.organization.usecase.query.ListClassificationsQuery::class,
    com.nsp.dashboard.organization.usecase.query.ListPeriodsQuery::class,
    com.nsp.dashboard.organization.usecase.query.ListProfessionalCategoriesQuery::class,
    com.nsp.dashboard.organization.usecase.query.ListSectorsQuery::class,
    com.nsp.dashboard.reporting.usecase.query.GetDashboardReportQuery::class,
    com.nsp.dashboard.reporting.usecase.query.GetMonthlyReportQuery::class,
    com.nsp.dashboard.reporting.usecase.query.GetNotificationConsistencyAuditQuery::class
])
class OpenApiSnapshotTest {
    @Autowired lateinit var mvc: MockMvc
    @Autowired lateinit var mapper: ObjectMapper
    @Test fun `gera OpenAPI real com operationIds unicos e schemas nomeados`() {
        val result = mvc.perform(get("/api/v1/v3/api-docs").contextPath("/api/v1")).andReturn()
        assertEquals(200,result.response.status,result.response.contentAsString)
        val document = mapper.readTree(result.response.contentAsString)
        val operations = document["paths"].properties().flatMap { path -> path.value.properties().filter { it.key in setOf("get","post","put","patch","delete") }.map { it.value } }
        val ids=operations.map { it["operationId"].asString() }
        assertTrue(ids.all { it.isNotBlank() }); assertEquals(ids.size,ids.distinct().size)
        assertTrue(document["components"]["schemas"].size()>20)
        assertNull(document["components"]["schemas"]["ApiResponseObject"],"Respostas de recursos devem ter schema concreto")
        assertNotNull(document["components"]["schemas"]["SpreadsheetUploadRequest"])
        assertNotNull(document["components"]["schemas"]["ApiErrorResponse"])
        assertEquals("previewSpreadsheetImport",document["paths"]["/files/spreadsheet-import/preview"]["post"]["operationId"].asString())
        for ((path,schema) in listOf("/files/spreadsheet-import" to "ApiResponseSpreadsheetImportResponse", "/files/spreadsheet-import/preview" to "ApiResponseSpreadsheetPreviewResponse"))
            assertEquals("#/components/schemas/$schema",document["paths"][path]["post"]["responses"]["200"]["content"]["application/json"]["schema"]["\$ref"].asString())
        assertEquals("notificationListPreview", document["paths"]["/files/notification-list/preview"]["post"]["operationId"].asString())
        assertNotNull(document["components"]["schemas"]["NotificationListPreviewResponse"])
        assertEquals("monitoringEntrySave", document["paths"]["/monitoring/entries/{id}"]["put"]["operationId"].asString())
        assertEquals("monitoringApprove", document["paths"]["/monitoring/approve"]["post"]["operationId"].asString())
        assertNotNull(document["components"]["schemas"]["MonitoringPanelResponse"])
        val analysis = document["paths"]["/reports/analysis"]["post"]
        assertEquals("reportingAnalysis", analysis["operationId"].asString())
        assertEquals("#/components/schemas/ApiResponseReportAnalysisResponse",
            analysis["responses"]["200"]["content"]["application/json"]["schema"]["\$ref"].asString())
        val facts = document["components"]["schemas"]["ReportAnalysisRequest"]["properties"]["facts"]
        val factsType = facts["type"]
        assertTrue(if (factsType.isArray) factsType.any { it.asString() == "object" } else factsType.asString() == "object")
        assertTrue(facts["additionalProperties"].asBoolean())
        val request=document["components"]["schemas"]["SpreadsheetUploadRequest"]
        assertEquals("binary",request["properties"]["file"]["format"].asString())
        // Carga modular (13/12/2026): escolha opcional das abas e o que tinha dado / o que entrou.
        assertNotNull(request["properties"]["blocks"]); assertFalse(request["required"].any { it.asString() == "blocks" })
        for (schema in listOf("SpreadsheetPreviewResponse","SpreadsheetImportResponse")) for (field in listOf("availableBlocks","selectedBlocks","blockProblems"))
            assertNotNull(document["components"]["schemas"][schema]["properties"][field],"$schema.$field")
        assertNotNull(document["components"]["schemas"]["SpreadsheetBlockProblemResponse"]["properties"]["kind"])
        assertEquals("sessionList", document["paths"]["/sessions"]["get"]["operationId"].asString())
        assertEquals("authLogout", document["paths"]["/auth/logout"]["post"]["operationId"].asString())
        assertNotNull(document["components"]["schemas"]["SessionResponse"]["properties"]["current"])
        assertEquals("xrayCreateRun",document["paths"]["/xray/runs"]["post"]["operationId"].asString())
        assertEquals("xrayWriteReading",document["paths"]["/xray/runs/{id}/reading"]["post"]["operationId"].asString())
        assertNotNull(document["components"]["schemas"]["XrayRunResponse"])
        assertNotNull(document["components"]["schemas"]["XrayFindingResponse"]["properties"]["isNew"])
        assertNull(document["components"]["schemas"]["XrayFindingResponse"]["properties"]["new"])
        for ((path,method,id) in listOf(Triple("/surgery/import/batches","get","surgeryImportBatches"),Triple("/surgery/import/batches/{id}/undo/check","post","surgeryImportUndoCheck"),
                Triple("/surgery/import/batches/{id}/undo","post","surgeryImportUndo"),Triple("/surgery/import/columns/{key}","delete","surgeryImportColumnForget"),
                Triple("/surgery/months/{competence}","delete","surgeryMonthDelete"),Triple("/surgery/checklists/{id}","delete","surgeryChecklistDelete"),Triple("/birth/import/batches","get","birthImportBatches"),
                Triple("/birth/months/{competence}/delete-check","get","birthMonthDeleteCheck")))
            assertEquals(id,document["paths"][path][method]["operationId"].asString())
        assertNotNull(document["components"]["schemas"]["SurgeryImportColumnsResponse"]["properties"]["pending"])
        assertNotNull(document["components"]["schemas"]["BirthImportUndoResponse"]["properties"]["keptChangedLater"])
        for (schema in listOf("SurgeryImportResponse","BirthImportResponse")) assertNotNull(document["components"]["schemas"][schema]["properties"]["changes"])
        for (schema in listOf("SurgeryImportUndoResponse","BirthImportUndoResponse")) for (field in listOf("restoredChanges","deletedItems"))
            assertNotNull(document["components"]["schemas"][schema]["properties"][field])
        assertNotNull(document["components"]["schemas"]["ImportChangeFieldResponse"]["properties"]["textHidden"])
        val artifact=mapper.writerWithDefaultPrettyPrinter().writeValueAsString(document)+"\n"
        Files.writeString(Path.of("openapi.json"),artifact)
    }
}

@Configuration(proxyBeanMethods = false)
@Profile("openapi-contract")
@EnableAutoConfiguration(excludeName = [
    "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration",
    "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration",
    "org.springframework.boot.data.jpa.autoconfigure.DataJpaRepositoriesAutoConfiguration",
    "org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration"
])
@Import(
    com.nsp.dashboard.identity.adapter.rest.ScreenAccessController::class,
    com.nsp.dashboard.xray.adapter.rest.XrayController::class,
    com.nsp.dashboard.xray.adapter.rest.XrayExceptionHandler::class,
    com.nsp.dashboard.monitoring.adapter.rest.MonitoringController::class,
    com.nsp.dashboard.monitoring.adapter.rest.MonitoringImportController::class,
    com.nsp.dashboard.surgery.adapter.rest.SurgeryController::class,
    com.nsp.dashboard.birth.adapter.rest.BirthController::class,
    com.nsp.dashboard.surgery.adapter.rest.SurgeryImportController::class,
    com.nsp.dashboard.birth.adapter.rest.BirthImportController::class,
    com.nsp.dashboard.surgery.adapter.rest.SurgeryMonthController::class,
    com.nsp.dashboard.birth.adapter.rest.BirthMonthController::class,
    com.nsp.dashboard.assistant.adapter.rest.AssistantController::class,
    com.nsp.dashboard.monitoring.adapter.rest.MonitoringExceptionHandler::class,
    com.nsp.dashboard.config.OpenApiConfig::class,
    com.nsp.dashboard.shared.web.GlobalExceptionHandler::class,
    com.nsp.dashboard.indicators.adapter.rest.IndicatorExceptionHandler::class,
    com.nsp.dashboard.notifications.adapter.rest.NotificationExceptionHandler::class,
    com.nsp.dashboard.reporting.adapter.rest.ReportingExceptionHandler::class,
    com.nsp.dashboard.files.adapter.rest.FilesExceptionHandler::class,
    com.nsp.dashboard.identity.adapter.rest.PermissionController::class,
    com.nsp.dashboard.identity.adapter.rest.UserController::class,
    com.nsp.dashboard.identity.adapter.rest.AuthController::class,
    com.nsp.dashboard.identity.adapter.rest.SessionController::class,
    com.nsp.dashboard.identity.adapter.rest.RoleController::class,
    com.nsp.dashboard.reporting.adapter.rest.ReportingController::class,
    com.nsp.dashboard.indicators.adapter.rest.ComplianceIndicatorController::class,
    com.nsp.dashboard.indicators.adapter.rest.FallRiskAssessmentController::class,
    com.nsp.dashboard.indicators.adapter.rest.PressureInjuryRiskAssessmentController::class,
    com.nsp.dashboard.organization.adapter.rest.PeriodController::class,
    com.nsp.dashboard.organization.adapter.rest.ProfessionalCategoryController::class,
    com.nsp.dashboard.organization.adapter.rest.SectorController::class,
    com.nsp.dashboard.organization.adapter.rest.ClassificationController::class,
    com.nsp.dashboard.audit.adapter.rest.AuditLogController::class,
    com.nsp.dashboard.notifications.adapter.rest.AdverseEventController::class,
    com.nsp.dashboard.notifications.adapter.rest.NotificationByProfessionalCategoryController::class,
    com.nsp.dashboard.notifications.adapter.rest.NotificationGrowthRateController::class,
    com.nsp.dashboard.notifications.adapter.rest.SelfNotificationController::class,
    com.nsp.dashboard.notifications.adapter.rest.NotificationByDescriptionController::class,
    com.nsp.dashboard.notifications.adapter.rest.NotificationByClassificationController::class,
    com.nsp.dashboard.notifications.adapter.rest.NotificationTotalController::class,
    com.nsp.dashboard.files.adapter.rest.SpreadsheetImportController::class,
    com.nsp.dashboard.files.adapter.rest.NotificationListImportController::class,
    com.nsp.dashboard.files.adapter.rest.DataImportController::class,
    com.nsp.dashboard.assistant.adapter.rest.SupportRequestController::class,
    com.nsp.dashboard.reporting.adapter.rest.DashboardGoalsController::class,
    com.nsp.dashboard.files.config.FilesWebConfig::class,
    com.nsp.dashboard.files.adapter.rest.SpreadsheetUploadResolver::class
)
class OpenApiContractConfiguration
