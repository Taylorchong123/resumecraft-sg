package com.example.domain

import com.example.data.model.ResumeDocument

data class SectionCompletion(
    val label: String,
    val isComplete: Boolean,
    val weight: Int,
    val stepIndex: Int,
    val hint: String
)

data class ResumeCompletion(
    val percent: Int,
    val completedSections: Int,
    val totalSections: Int,
    val sections: List<SectionCompletion>
)

object CompletionCalculator {
    fun calculate(resume: ResumeDocument): ResumeCompletion {
        val info = resume.personalInfo
        val personalDone = info.fullName.isNotBlank() && info.email.isNotBlank() && info.phone.isNotBlank()
        val summaryDone = resume.summary.trim().length >= 40
        val expDone = resume.experiences.any { it.jobTitle.isNotBlank() && it.company.isNotBlank() }
        val eduDone = resume.educations.any { it.institution.isNotBlank() && it.qualification.isNotBlank() }
        val skillsDone = resume.skills.allSkills().size >= 3
        val certDone = resume.certifications.any { it.name.isNotBlank() }
        val projectDone = resume.projects.any { it.title.isNotBlank() }
        val langDone = resume.languages.any { it.language.isNotBlank() }
        val addDone = resume.additionalInfo.any { it.title.isNotBlank() }

        val sections = listOf(
            SectionCompletion("Personal Info", personalDone, 20, 0, "Add full name, email and phone"),
            SectionCompletion("Summary", summaryDone, 15, 1, "Write a concise 2–4 line intro"),
            SectionCompletion("Experience", expDone, 25, 2, "Add role, company and key bullets"),
            SectionCompletion("Education", eduDone, 15, 3, "Add qualification and institution"),
            SectionCompletion("Skills", skillsDone, 10, 4, "List at least 3 relevant skills"),
            SectionCompletion("Certifications", certDone, 5, 5, "Add credentials if applicable"),
            SectionCompletion("Projects", projectDone, 5, 6, "Showcase key deliverables"),
            SectionCompletion("Languages", langDone, 3, 7, "Include spoken/written languages"),
            SectionCompletion("Additional Info", addDone, 2, 8, "Volunteer work, awards or CCAs")
        )

        val score = sections.filter { it.isComplete }.sumOf { it.weight }.coerceIn(0, 100)
        return ResumeCompletion(
            percent = score,
            completedSections = sections.count { it.isComplete },
            totalSections = sections.size,
            sections = sections
        )
    }
}
