package com.example.data.repository

import com.example.data.model.AdditionalInfoItem
import com.example.data.model.Certification
import com.example.data.model.Education
import com.example.data.model.LanguageEntry
import com.example.data.model.PersonalInfo
import com.example.data.model.ProjectItem
import com.example.data.model.ResumeDocument
import com.example.data.model.ResumeTemplateId
import com.example.data.model.SkillGroups
import com.example.data.model.WorkExperience
import java.util.UUID

object DemoResumeFactory {
    fun createSingaporeDemoResume(
        templateId: ResumeTemplateId = ResumeTemplateId.MODERN_PROFESSIONAL
    ): ResumeDocument {
        val now = System.currentTimeMillis()
        return ResumeDocument(
            id = "demo-${UUID.randomUUID().toString().take(8)}",
            title = "Demo: Senior Business Analyst (SG)",
            templateId = templateId,
            isDemo = true,
            personalInfo = PersonalInfo(
                fullName = "Wei Ming Tan",
                targetRole = "Senior Business Analyst — FinTech & Digital Banking",
                email = "weiming.tan@example.sg",
                phone = "+65 9123 4567",
                location = "Singapore",
                linkedInUrl = "linkedin.com/in/weiming-tan-sg",
                portfolioUrl = "weimingtan.sg",
                includePhoto = false
            ),
            summary = "Analytical Senior Business Analyst with over 5 years of experience delivering digital banking and payments initiatives in Singapore. Proven track record translating complex regulatory and customer requirements into scalable product specifications in collaboration with engineering, compliance, and regional stakeholders. Committed to measurable operational improvements and clear documentation.",
            experiences = listOf(
                WorkExperience(
                    id = UUID.randomUUID().toString(),
                    jobTitle = "Senior Business Analyst",
                    company = "Harbourline Digital Bank",
                    location = "Singapore",
                    startDate = "2023-03",
                    endDate = "",
                    isCurrent = true,
                    bullets = listOf(
                        "Led requirements gathering and UAT coordination for PayNow corporate onboarding enhancements, reducing manual review turnaround time by 32%.",
                        "Partnered with product, engineering, and MAS compliance stakeholders to deliver automated transaction monitoring alerts across 4 business lines.",
                        "Developed SQL dashboards tracking weekly onboarding funnel drop-offs, informing two UX revisions that lifted completion rates from 68% to 79%."
                    )
                ),
                WorkExperience(
                    id = UUID.randomUUID().toString(),
                    jobTitle = "Business Analyst",
                    company = "Meridian Cloud Systems Pte Ltd",
                    location = "Singapore",
                    startDate = "2020-07",
                    endDate = "2023-02",
                    isCurrent = false,
                    bullets = listOf(
                        "Drafted functional specifications and user stories for a regional ERP migration covering Singapore and Malaysia finance teams.",
                        "Facilitated Agile sprint ceremonies and backlog refinement with a 9-person cross-functional squad, improving on-time release delivery.",
                        "Standardised API integration test scripts in Jira and Confluence, cutting post-release defect escalations by 25%."
                    )
                )
            ),
            educations = listOf(
                Education(
                    id = UUID.randomUUID().toString(),
                    institution = "National University of Singapore (NUS)",
                    qualification = "Bachelor of Computing (Honours)",
                    fieldOfStudy = "Information Systems",
                    graduationDate = "2020-05",
                    results = "Second Upper Honours",
                    highlights = "Relevant coursework: Enterprise Systems, Data Analytics, Software Project Management"
                )
            ),
            skills = SkillGroups(
                technicalSkills = listOf("SQL", "Tableau", "Power BI", "Jira", "Confluence", "BPMN", "REST APIs", "Excel (Pivot & VBA)"),
                softSkills = listOf("Stakeholder Management", "Requirements Elicitation", "Agile Facilitation", "Technical Writing"),
                industrySkills = listOf("Digital Banking", "PayNow & FAST", "UAT Governance", "PDPA & MAS Compliance Awareness")
            ),
            certifications = listOf(
                Certification(
                    id = UUID.randomUUID().toString(),
                    name = "Certified Business Analysis Professional (CBAP)",
                    issuingOrganisation = "IIBA",
                    dateObtained = "2024-06"
                ),
                Certification(
                    id = UUID.randomUUID().toString(),
                    name = "Professional Scrum Product Owner I (PSPO I)",
                    issuingOrganisation = "Scrum.org",
                    dateObtained = "2022-04"
                )
            ),
            projects = listOf(
                ProjectItem(
                    id = UUID.randomUUID().toString(),
                    title = "SME Cashflow Insights Dashboard",
                    roleOrContext = "Internal Analytics Initiative",
                    description = "Designed an executive reporting suite consolidating invoice settlement cycles and recurring payment trends for SME clients.",
                    technologies = listOf("SQL", "Power BI", "Figma"),
                    outcomes = "Adopted by 18 relationship managers during quarterly portfolio reviews, saving approximately 4 hours of manual spreadsheet preparation weekly."
                )
            ),
            languages = listOf(
                LanguageEntry(UUID.randomUUID().toString(), "English", "Native / Bilingual"),
                LanguageEntry(UUID.randomUUID().toString(), "Mandarin Chinese", "Professional Working")
            ),
            additionalInfo = listOf(
                AdditionalInfoItem(
                    id = UUID.randomUUID().toString(),
                    category = "Volunteer Work",
                    title = "Digital Literacy Mentor",
                    organisation = "SG Digital Office Community Programme",
                    date = "2022-01",
                    details = "Guided seniors on safe digital banking practices and scam-prevention tools across monthly neighbourhood workshops."
                )
            ),
            createdAt = now,
            updatedAt = now
        )
    }
}
