package com.example.domain.model

/**
 * Official 8 Faculties/Schools and 47 Study Programs from RAMA Universitas Malikussaleh
 * mapped directly from /view/divisions/ and /cgi/search/advanced (`department` filter values).
 */
object ProgramCatalog {
    val programs: List<DivisionNode> = listOf(
        // FEB - Fakultas Ekonomi dan Bisnis
        DivisionNode("EKP/", "60201", "S1 Ekonomi Pembangunan", "FEB/", "Fakultas Ekonomi dan Bisnis", "KODEPRODI60201#S1_Ekonomi_Pembangunan", 297),
        DivisionNode("EKIS/", "60202", "S1 Ekonomi Syariah", "FEB/", "Fakultas Ekonomi dan Bisnis", "KODEPRODI60202#S1_Ekonomi_Syariah", 351),
        DivisionNode("Manajemen/", "61201", "S1 Manajemen", "FEB/", "Fakultas Ekonomi dan Bisnis", "KODEPRODI61201#S1_Manajemen", 955),
        DivisionNode("Akuntansi/", "62201", "S1 Akuntansi", "FEB/", "Fakultas Ekonomi dan Bisnis", "KODEPRODI62201#S1_Akuntansi", 541),
        DivisionNode("PDPK/", "63412", "D3 Kesekretariatan", "FEB/", "Fakultas Ekonomi dan Bisnis", "KODEPRODI63412#D3_Kesekretariatan", 15),
        DivisionNode("Kewira/", "94202", "S1 Kewirausahaan", "FEB/", "Fakultas Ekonomi dan Bisnis", "KODEPRODI94202#S1_Kewirausahaan", 72),

        // FH - Fakultas Hukum
        DivisionNode("Hukum/", "74201", "S1 Hukum", "FH/", "Fakultas Hukum", "KODEPRODI74201#S1_Hukum", 839),

        // FISIP - Fakultas Ilmu Sosial dan Ilmu Politik
        DivisionNode("AdmPublik/", "63201", "S1 Administrasi Publik", "FISIP/", "Fakultas Ilmu Sosial dan Ilmu Politik", "KODEPRODI63201#S1_Administrasi_Publik", 525),
        DivisionNode("AdmBisnis/", "63211", "S1 Administrasi Bisnis", "FISIP/", "Fakultas Ilmu Sosial dan Ilmu Politik", "KODEPRODI63211#S1_Administrasi_Bisnis", 222),
        DivisionNode("Politik/", "67201", "S1 Ilmu Politik", "FISIP/", "Fakultas Ilmu Sosial dan Ilmu Politik", "KODEPRODI67201#S1_Ilmu_Politik", 162),
        DivisionNode("Sosiologi/", "69201", "S1 Sosiologi", "FISIP/", "Fakultas Ilmu Sosial dan Ilmu Politik", "KODEPRODI69201#S1_Sosiologi", 237),
        DivisionNode("ILKOM/", "70201", "S1 Ilmu Komunikasi", "FISIP/", "Fakultas Ilmu Sosial dan Ilmu Politik", "KODEPRODI70201#S1_Ilmu_Komunikasi", 649),
        DivisionNode("Antropologi/", "82201", "S1 Antropologi", "FISIP/", "Fakultas Ilmu Sosial dan Ilmu Politik", "KODEPRODI82201#S1_Antropologi", 117),

        // FK - Fakultas Kedokteran
        DivisionNode("PendidikanDokter/", "11201", "S1 Kedokteran", "FK/", "Fakultas Kedokteran", "KODEPRODI11201#S1_Kedokteran", 213),
        DivisionNode("ProfesiDokter/", "11901", "Profesi Pendidikan Profesi Dokter", "FK/", "Fakultas Kedokteran", "KODEPRODI11901#Profesi_Pendidikan_Profesi_Dokter", 16),
        DivisionNode("Keperawatan/", "14401", "D3 Keperawatan", "FK/", "Fakultas Kedokteran", "KODEPRODI14401#D3_Keperawatan", 60),
        DivisionNode("Psikologi/", "73201", "S1 Psikologi", "FK/", "Fakultas Kedokteran", "KODEPRODI73201#S1_Psikologi", 420),

        // FKIP - Fakultas Keguruan dan Ilmu Pendidikan
        DivisionNode("PVTM/", "83203", "S1 Pendidikan Vokasional Teknik Mesin", "FKIP/", "Fakultas Keguruan dan Ilmu Pendidikan", "KODEPRODI83203#S1_Pendidikan_Vokasional_Teknik_Mesin", 56),
        DivisionNode("Metematika/", "84202", "S1 Pendidikan Matematika", "FKIP/", "Fakultas Keguruan dan Ilmu Pendidikan", "KODEPRODI84202#S1_Pendidikan_Matematika", 214),
        DivisionNode("Fisika/", "84203", "S1 Pendidikan Fisika", "FKIP/", "Fakultas Keguruan dan Ilmu Pendidikan", "KODEPRODI84203#S1_Pendidikan_Fisika", 101),
        DivisionNode("Kimia/", "84204", "S1 Pendidikan Kimia", "FKIP/", "Fakultas Keguruan dan Ilmu Pendidikan", "KODEPRODI84204#S1_Pendidikan_Kimia", 115),
        DivisionNode("PBI/", "88201", "S1 Pendidikan Bahasa Indonesia", "FKIP/", "Fakultas Keguruan dan Ilmu Pendidikan", "KODEPRODI88201#S1_Pendidikan_Bahasa_Indonesia", 203),

        // FP - Fakultas Pertanian
        DivisionNode("Kelautan/", "54241", "S1 Ilmu Kelautan", "FP/", "Fakultas Pertanian", "KODEPRODI54241#S1_Ilmu_Kelautan", 101),
        DivisionNode("AGB/", "54201", "S1 Agribisnis", "FP/", "Fakultas Pertanian", "KODEPRODI54201#S1_Agribisnis", 328),
        DivisionNode("AET/", "54211", "S1 Agroekoteknologi", "FP/", "Fakultas Pertanian", "KODEPRODI54211#S1_Agroekoteknologi", 561),
        DivisionNode("AKT/", "54243", "S1 Akuakultur", "FP/", "Fakultas Pertanian", "KODEPRODI54243#S1_Akuakultur", 141),

        // FT - Fakultas Teknik
        DivisionNode("Elektro/", "20201", "S1 Teknik Elektro", "FT/", "Fakultas Teknik", "KODEPRODI20201#S1_Teknik_Elektro", 280),
        DivisionNode("Mesin/", "21201", "S1 Teknik Mesin", "FT/", "Fakultas Teknik", "KODEPRODI21201#S1_Teknik_Mesin", 311),
        DivisionNode("Sipil/", "22201", "S1 Teknik Sipil", "FT/", "Fakultas Teknik", "KODEPRODI22201#S1_Teknik_Sipil", 598),
        DivisionNode("Arsitektur/", "23201", "S1 Arsitektur", "FT/", "Fakultas Teknik", "KODEPRODI23201#S1_Arsitektur", 299),
        DivisionNode("TeKim/", "24201", "S1 Teknik Kimia", "FT/", "Fakultas Teknik", "KODEPRODI24201#S1_Teknik_Kimia", 440),
        DivisionNode("Industri/", "26201", "S1 Teknik Industri", "FT/", "Fakultas Teknik", "KODEPRODI26201#S1_Teknik_Industri", 475),
        DivisionNode("Material/", "28201", "S1 Teknik Material", "FT/", "Fakultas Teknik", "KODEPRODI28201#S1_Teknik_Material", 48),
        DivisionNode("Informatika/", "55201", "S1 Teknik Informatika", "FT/", "Fakultas Teknik", "KODEPRODI55201#S1_Teknik_Informatika", 915),
        DivisionNode("SistemInformasi/", "57201", "S1 Sistem Informasi", "FT/", "Fakultas Teknik", "KODEPRODI57201#S1_Sistem_Informasi", 499),
        DivisionNode("Logistik/", "63315", "S1 Teknik Logistik", "FT/", "Fakultas Teknik", "KODEPRODI63315#S1_Teknik_Logistik", 19),

        // PASCA - Pascasarjana
        DivisionNode("MTET/", "21101", "S2 Teknik Energi Terbarukan", "PASCA/", "Pascasarjana", "KODEPRODI21101#S2_Teknik_Energi_Terbarukan", 30),
        DivisionNode("MTS/", "22101", "S2 Teknik Sipil", "PASCA/", "Pascasarjana", "KODEPRODI22101#S2_Teknik_Sipil", 46),
        DivisionNode("PMAGB/", "54101", "S2 Agribisnis", "PASCA/", "Pascasarjana", "KODEPRODI54101#S2_Agribisnis", 35),
        DivisionNode("PMAET/", "54111", "S2 Agroekoteknologi", "PASCA/", "Pascasarjana", "KODEPRODI54111#S2_Agroekoteknologi", 52),
        DivisionNode("PMEKP/", "60102", "S2 Ekonomi Pembangunan", "PASCA/", "Pascasarjana", "KODEPRODI60102#S2_Ekonomi_Pembangunan", 7),
        DivisionNode("PPIM/", "61101", "S2 Ilmu Manajemen", "PASCA/", "Pascasarjana", "KODEPRODI61101#S2_Ilmu_Manajemen", 106),
        DivisionNode("MagisterAkuntansi/", "62101", "S2 Ilmu Akuntansi", "PASCA/", "Pascasarjana", "KODEPRODI62101#S2_Ilmu_Akuntansi", 9),
        DivisionNode("MAP/", "63103", "S2 Administrasi Publik", "PASCA/", "Pascasarjana", "KODEPRODI63103#S2_Administrasi_Publik", 53),
        DivisionNode("MagisterSosiologi/", "69101", "S2 Sosiologi", "PASCA/", "Pascasarjana", "KODEPRODI69101#S2_Sosiologi", 24),
        DivisionNode("MTI/", "71102", "S2 Teknologi Informasi", "PASCA/", "Pascasarjana", "KODEPRODI71102#S2_Teknologi_Informasi", 48),
        DivisionNode("MagisterHukum/", "74101", "S2 Hukum", "PASCA/", "Pascasarjana", "KODEPRODI74101#S2_Hukum", 173),
    )

    fun groupedByFaculty(liveCounts: Map<String, Int> = emptyMap()): List<FacultyGroup> {
        val merged = programs.map { p ->
            val live = liveCounts[p.slug]
            if (live != null) p.copy(count = live) else p
        }
        return merged.groupBy { it.facultyCode to it.facultyName }.map { (fac, list) ->
            val facLive = liveCounts[fac.first]
            FacultyGroup(
                slug = fac.first,
                name = fac.second,
                count = facLive ?: list.sumOf { it.count },
                programs = list
            )
        }
    }

    fun findByDepartmentFilter(filterValue: String): DivisionNode? =
        programs.firstOrNull { it.departmentFilterValue == filterValue || it.code == filterValue }

    val itemTypes: List<Pair<String, String>> = listOf(
        "" to "Semua Tipe Karya",
        "thesis" to "Thesis (D3 / S1 / S2)",
        "book" to "Buku & Panduan",
        "article" to "Artikel Jurnal",
        "conference_item" to "Prosiding Konferensi",
        "monograph" to "Monograf",
        "book_section" to "Bab Buku"
    )
}
