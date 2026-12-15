package com.bd2germany.app.data.guides

/**
 * Bundled guide content. Rules and amounts change: each guide points students
 * to the official source to confirm before they act.
 */
data class GuideStep(val title: String, val body: String)
data class ChecklistItem(val id: String, val text: String)

data class Guide(
    val id: String,
    val title: String,
    val subtitle: String,
    val iconKey: String,
    val steps: List<GuideStep> = emptyList(),
    val checklist: List<ChecklistItem> = emptyList(),
    val source: String? = null,
)

const val PRONUNCIATION_GUIDE_ID = "pronunciation"

object GuideContent {
    val guides = listOf(
        Guide(
            id = "roadmap",
            title = "Your 12–18 month roadmap",
            subtitle = "What to do and when",
            iconKey = "map",
            steps = listOf(
                GuideStep("18–12 months before", "Shortlist programs in this app, read each program's requirements and note the deadlines. Start preparing for IELTS and, if you can, basic German (A1)."),
                GuideStep("12–9 months before", "Take IELTS Academic (most programs ask for 6.0–6.5). Collect certificates and transcripts, ask two teachers for recommendation letters, and draft your CV and statement of purpose."),
                GuideStep("9–6 months before", "Apply. Winter intake (starts October) deadlines are usually between January and July; summer intake (starts April) usually between July and January. Apply for a VPD from uni-assist early, as it takes several weeks."),
                GuideStep("6–3 months before", "When an admission letter arrives, open a blocked account, arrange health insurance, then register on the Consular Services Portal (digital.diplo.de) and upload your visa documents. Note that the visa can only be issued within 3 months of your arrival date."),
                GuideStep("3–0 months before", "Get the visa, find accommodation (student dorms fill up fast), book the flight and prepare documents for your first weeks in Germany."),
            ),
        ),
        Guide(
            id = "bachelor",
            title = "Bachelor's route after HSC",
            subtitle = "Studienkolleg or one year of university",
            iconKey = "school",
            steps = listOf(
                GuideStep("Is HSC enough?", "Usually not for direct entry. German universities treat Bangladeshi HSC as giving access to a Studienkolleg (preparatory course), not straight to a bachelor's degree."),
                GuideStep("Option 1: Studienkolleg", "A one-year preparatory course that ends with the Feststellungsprüfung exam. You first pass an entrance test. Most are taught in German, so you usually need German at B1–B2 level."),
                GuideStep("Option 2: Study first in Bangladesh", "Successfully completing one or two years at a recognised university in Bangladesh, in a related subject, can give direct access to a bachelor's in that subject area."),
                GuideStep("Check your exact case", "Use the DAAD admission requirements database and the university's international office to confirm what applies to your certificates."),
                GuideStep("English-taught options", "There are English-taught bachelor's programs, mostly at universities of applied sciences. Filter by Bachelor in Find programs."),
            ),
            source = "https://www.daad.de/en/studying-in-germany/requirements/",
        ),
        Guide(
            id = "master",
            title = "Master's route",
            subtitle = "From a Bangladeshi bachelor's to a German master's",
            iconKey = "graduation",
            steps = listOf(
                GuideStep("Check recognition", "Make sure your university and degree are recognised (the anabin database is a good start). Four-year bachelor's degrees are generally the strongest fit."),
                GuideStep("Match the subject", "German programs check that your courses match theirs. Use the ECTS matcher to see if you have enough credits in each required area."),
                GuideStep("Convert your grade", "Use the VPD calculator. Many competitive programs look for German grades around 2.5 or better."),
                GuideStep("Prepare your application", "Usually: transcripts, degree certificate, IELTS, CV, statement of purpose, recommendation letters and sometimes GRE or a VPD."),
                GuideStep("Apply widely", "Apply to several programs with different competitiveness: a few ambitious ones, several good matches and some safer choices."),
            ),
        ),
        Guide(
            id = "documents",
            title = "Document checklist",
            subtitle = "Tick off what you've prepared",
            iconKey = "checklist",
            checklist = listOf(
                ChecklistItem("passport", "Valid passport (valid for your whole stay if possible)"),
                ChecklistItem("ssc_hsc", "SSC and HSC certificates and mark sheets"),
                ChecklistItem("bachelor", "Bachelor's certificate and full transcript (for master's)"),
                ChecklistItem("ielts", "IELTS / TOEFL score report"),
                ChecklistItem("cv", "CV in Europass or German style"),
                ChecklistItem("sop", "Statement of purpose / motivation letter"),
                ChecklistItem("lor", "Two letters of recommendation"),
                ChecklistItem("vpd", "VPD from uni-assist (if the university asks for one)"),
                ChecklistItem("certified", "Certified copies of certificates, if required"),
                ChecklistItem("admission", "Admission letter"),
                ChecklistItem("blocked", "Blocked account confirmation"),
                ChecklistItem("insurance", "Health insurance (travel + student insurance)"),
                ChecklistItem("visa_form", "Completed visa application"),
                ChecklistItem("birth", "Birth certificate showing both parents' names"),
                ChecklistItem("photos", "Biometric passport photos (35 × 45 mm)"),
                ChecklistItem("accommodation", "Proof of accommodation (if available)"),
            ),
        ),
        Guide(
            id = "uniassist",
            title = "uni-assist and VPD",
            subtitle = "How the application service works",
            iconKey = "assignment",
            steps = listOf(
                GuideStep("What is uni-assist?", "A service many German universities use to check international applications. The program page in this app tells you if a program uses it."),
                GuideStep("Create an account", "Register on the uni-assist portal, fill in your education history and upload your documents."),
                GuideStep("Pay the fee", "There is a fee for the first application and a smaller fee for each extra application in the same semester. Check the current amounts on uni-assist."),
                GuideStep("VPD", "Some universities ask for a VPD (Vorprüfungsdokumentation): uni-assist's official evaluation and German-scale conversion of your grade. You then apply directly to the university with it."),
                GuideStep("Plan for time", "Processing can take 4–6 weeks or longer near deadlines. Apply at least two months before the deadline."),
            ),
            source = "https://www.uni-assist.de/en/",
        ),
        Guide(
            id = "language",
            title = "Language tests",
            subtitle = "IELTS, TOEFL and German",
            iconKey = "translate",
            steps = listOf(
                GuideStep("English-taught programs", "Most ask for IELTS Academic 6.0–6.5 (no band below 5.5–6.0) or TOEFL iBT around 80–90. Some accept a medium-of-instruction letter, but many do not."),
                GuideStep("German-taught programs", "Usually require TestDaF or DSH at C1 level."),
                GuideStep("Learn some German anyway", "Even for English programs, A1–B1 German helps hugely with part-time jobs, housing and daily life. The Goethe-Institut in Dhaka offers courses and exams."),
            ),
        ),
        Guide(
            id = "money",
            title = "Blocked account and costs",
            subtitle = "Proving you can support yourself",
            iconKey = "money",
            steps = listOf(
                GuideStep("How much?", "For 2025/26 the required amount is €11,904 per year (€992 per month). The embassy can change this, so confirm the current figure before you transfer."),
                GuideStep("Open the account", "Blocked accounts are opened online with approved providers. You receive a confirmation for your visa application."),
                GuideStep("Sending money from Bangladesh", "Student remittances go through an authorised dealer bank in Bangladesh, following Bangladesh Bank rules. Ask your bank about opening a student file early."),
                GuideStep("Other costs", "Semester contribution (≈ €100–400 per semester), health insurance (≈ €130–140 per month for public student insurance), and tuition in Baden-Württemberg (€1,500 per semester) or at TUM."),
            ),
            source = "https://www.auswaertiges-amt.de/en/sperrkonto/388600",
        ),
        Guide(
            id = "visa",
            title = "Student visa from Dhaka",
            subtitle = "The new online portal (CSP) and VFS",
            iconKey = "flight",
            steps = listOf(
                GuideStep("1. Register on the Consular Services Portal", "Student visas from Dhaka now start online at digital.diplo.de (the Consular Services Portal, CSP). You can register only once you have a valid admission letter. Answer the questionnaire and you are sorted into the right visa category. The old appointment waiting list is closed."),
                GuideStep("2. Upload every document", "Upload all documents into the portal's sections before you submit: passport, school certificates, admission letter, motivation letter, CV, language certificate, birth certificate, proof of money and health insurance, plus tuition fee proof if you pay fees. The next guide, \"Visa portal (CSP) step by step\", has the full checklist and upload rules."),
                GuideStep("3. Wait for the preliminary review", "After you submit, you pay VFS a small review fee by card. Your upload is then checked online, and you may be asked to correct or replace documents. When the review is complete, the portal tells you to book an appointment."),
                GuideStep("4. Book and attend VFS", "Book your appointment directly with VFS Global. At VFS you hand in your original documents (certified copies are not accepted) and give your fingerprints. Pay the visa fee in BDT; it is not refunded if the visa is refused."),
                GuideStep("5. Interview, if invited", "The embassy may invite you to an interview. Be ready to explain why this program, why Germany, how you will pay, and your plans after graduating."),
                GuideStep("6. Decision and passport", "Processing takes around 4 weeks or more. VFS contacts you when your passport is ready. The visa can only be issued within 3 months of your arrival date, so don't apply too early, and don't book a non-refundable flight before the visa is issued."),
            ),
            source = "https://dhaka.diplo.de/bd-en/service/2685884-2685884",
        ),
        Guide(
            id = "csp",
            title = "Visa portal (CSP) step by step",
            subtitle = "What to fill in and upload",
            iconKey = "assignment",
            checklist = listOf(
                ChecklistItem("csp_passport", "1. Passport: issued within the last 10 years, valid at least 3 more months after your planned entry, two empty pages. Upload the photo/data page, every page with visas or entry stamps, and the signature page"),
                ChecklistItem("csp_school", "2. Highest school-leaving certificate (for Bangladeshi students usually HSC, plus your bachelor's degree for a master's)"),
                ChecklistItem("csp_admission", "3. Admission letter for a full-time degree program in Germany"),
                ChecklistItem("csp_motivation", "4. Motivation letter: why Germany, why this program, your plans after graduating. In German, or with a German translation"),
                ChecklistItem("csp_cv", "5. CV as a table, in date order up to today: education, training, work, skills. In German, or with a German translation"),
                ChecklistItem("csp_language", "6. Language certificate for your program (usually at least B2): IELTS or TOEFL for English; DSH, DSD level 2 or similar for German"),
                ChecklistItem("csp_birth", "7. Official birth certificate that shows both parents' names"),
                ChecklistItem("csp_money", "8. Proof of money: blocked account (€11,904), declaration of commitment from someone in Germany, scholarship/funding, or education loan"),
                ChecklistItem("csp_insurance", "9. Health insurance valid from the day you enter Germany (statutory: confirmation plus about 3 months of incoming insurance; private: must match statutory cover, travel insurance alone is not enough)"),
                ChecklistItem("csp_tuition", "If your university charges tuition: one merged PDF proving you paid the first semester and can pay the second (or both paid)"),
                ChecklistItem("csp_german_extra", "If asked: German certificate (at least B2) in the separate German-language section"),
                ChecklistItem("csp_translations", "Translations into German or English for every document issued in Bangla"),
            ),
            steps = listOf(
                GuideStep("Before you start", "You need a valid admission letter to register. Scan everything clearly: files must be PDF, JPG or PNG and at most 10 MB each. Students report that big files often fail to upload, so try to keep each file under 2 MB. Keep the originals; you will show them at VFS later. Have German versions of your documents ready: the review sometimes asks for the German version only. Where an English version is requested, you can merge the English and German versions into one PDF."),
                GuideStep("1. Create your account", "Go to digital.diplo.de, create an account with your own email address and log in. Use an email and phone number you check every day, because the embassy and VFS contact you there."),
                GuideStep("2. Choose the visa and location", "Answer the portal's questions: national visa (D), purpose study (bachelor's or master's), and the German Embassy Dhaka as the place of application. The portal then shows the document sections for your case: 9 for most students, 10 or 11 if you pay tuition fees."),
                GuideStep("3. Fill in the application form", "Complete the online form with exactly the same details as in your passport and admission letter. Check names, dates of birth and passport numbers twice."),
                GuideStep("4. Write the motivation letter and CV", "Explain why Germany, why this program and what you plan after graduating. It also helps to say what you studied before and how it connects. Put the CV in a table. Both must be in German or come with a German translation. A sworn translator isn't required, but the translation must be complete and easy to understand."),
                GuideStep("5. Upload each document in its section", "Use the checklist above. Upload all pages of multi-page documents. Documents not in German or English need a German or English translation; it doesn't have to be sworn, but it must be complete, correct and match the original."),
                GuideStep("6. Tuition fees", "If the admission letter mentions tuition fees, the portal adds a section for proof of payment: merge the receipt for the first semester and proof that you can pay the second (or proof of both) into one PDF. If your university charges fees but the letter doesn't say so, you get an extra section to upload the fee proof separately. You can also add the fees to your blocked account; then upload the blocked account confirmation and note that everything above €11,904 is for tuition. Without this, the portal won't let you submit."),
                GuideStep("7. Submit and pay the review fee", "Submit only when every section is filled. A few days later you are asked to pay VFS a preliminary review fee (students report 1,397 BDT; check the amount shown in your portal). Any normal debit or credit card works, without a dollar endorsement. bKash, Nagad and merchant accounts are not accepted. Keep the receipt."),
                GuideStep("8. Fix any corrections", "After payment your documents are reviewed. If something needs changing, the portal shows a comment, for example \"submit only offer letter, only German version\". Use the \"Update supporting documents\" option to upload the corrected file. There is an optional comment box (up to 500 characters) where you can say what the file is. Reviews arrive at different times for different students, and not everyone gets the same corrections, so don't panic if a friend's update came first."),
                GuideStep("9. Book VFS", "After the review, the portal tells you to book an appointment with VFS Global. Take your passport, appointment letter and all original documents. At VFS you give fingerprints and pay the visa fee in BDT (not refunded if the visa is refused)."),
                GuideStep("10. Interview and decision", "The embassy may invite you to an interview. A decision takes around 4 weeks or more, and VFS tells you when to collect your passport. The visa is issued no earlier than 3 months before your arrival date."),
            ),
            source = "https://dhaka.diplo.de/bd-en/service/2685884-2685884",
        ),
        Guide(
            id = "arrival",
            title = "Your first weeks in Germany",
            subtitle = "Registration, permit, work rules",
            iconKey = "home",
            steps = listOf(
                GuideStep("Register your address (Anmeldung)", "Within two weeks of moving in, register at the local citizens' office (Bürgeramt)."),
                GuideStep("Enrol and insure", "Complete enrolment at the university and activate your public student health insurance."),
                GuideStep("Residence permit", "Apply at the local foreigners' office (Ausländerbehörde) before your visa expires."),
                GuideStep("Bank, SIM and travel", "Open a German bank account and get a SIM card. Your semester ticket or the Deutschlandticket covers local transport."),
                GuideStep("Working while studying", "Students from outside the EU may work 140 full days or 280 half days per year. University student-assistant jobs (HiWi) are a good option."),
            ),
        ),
        Guide(
            id = PRONUNCIATION_GUIDE_ID,
            title = "Fix German pronunciation",
            subtitle = "If 🔊 sounds wrong or stays silent",
            iconKey = "voice",
            steps = listOf(
                GuideStep("Why it happens", "BD2Germany reads phrases with your phone's own text-to-speech engine. Many phones come with an engine (for example \"AIService TTS\") that has no German voice, so it reads German like English or says nothing."),
                GuideStep("Install Google's free engine", "Open the Play Store and install \"Speech Recognition & Synthesis\" by Google. It is free and often already installed. Use the Get engine button below."),
                GuideStep("Make it the preferred engine", "Open Settings › Text-to-speech output (button below) and set Preferred engine to \"Speech Recognition & Synthesis\". On Samsung or Xiaomi look under General management or Additional settings › Languages & input › Text-to-speech."),
                GuideStep("Download the German voice", "Tap the gear icon next to the engine › Install voice data › Deutsch (German) and download it. Add বাংলা (Bangla) too if you want Bangla translations read aloud. Wi-Fi is best: each voice is a few dozen MB."),
                GuideStep("Test it", "In Settings tap Play to hear a sample, then come back to German for daily life and tap 🔊. Still wrong? Lower the speech rate in the same settings page, or restart the phone once."),
            ),
        ),
        Guide(
            id = "transport",
            title = "Getting around: Deutschlandticket & semester ticket",
            subtitle = "Buses, trams, U-Bahn, S-Bahn and trains",
            iconKey = "transport",
            steps = listOf(
                GuideStep("The Deutschlandticket", "One monthly ticket for all local and regional public transport in Germany: buses, trams, U-Bahn (subway), S-Bahn (suburban trains) and regional trains (RE, RB). It costs €63 a month in 2026 and €66.80 from January 2027. It is a monthly subscription you can cancel, it is personal (carry your ID or passport) and it is 2nd class only."),
                GuideStep("What it does not cover", "Long-distance trains (ICE, IC, EC), FlixBus and FlixTrain, and 1st class. For those, buy a separate ticket in the DB Navigator app or on bahn.de. Book early and look for Sparpreis (saver) fares."),
                GuideStep("Your semester ticket", "Most universities include a semester ticket in the semester fee you pay at enrolment. At many universities it is the Deutschlandsemesterticket: the full Deutschlandticket at 60% of the price (about €38 a month in 2026), valid all over Germany. Some universities only offer a local ticket, so check your university's student union (AStA) page."),
                GuideStep("Don't pay twice", "If your semester ticket is already a Deutschlandsemesterticket, do not buy a Deutschlandticket. If your first semester has not started yet, a monthly Deutschlandticket is the easiest way to travel in your first weeks; cancel it before the semester ticket starts."),
                GuideStep("Using buses, trams and the U-Bahn", "Stops are marked H (Haltestelle) for bus and tram, U for subway and S for suburban trains. Doors often open only when you press the button. There are no barriers, but inspectors check tickets: riding without a valid ticket costs a €60 fine."),
                GuideStep("Plan your trips", "Use the map's Public transport layer to see the lines in your city and the How to get there button for routes. The DB Navigator app shows trains and most local buses and trams; your city's own transport app (for example BVG in Berlin or MVV in Munich) is often best for local trips."),
                GuideStep("From the airport", "Frankfurt, Munich, Berlin, Düsseldorf, Hamburg and other airports have S-Bahn or regional train links, all covered by the Deutschlandticket. For an ICE from Frankfurt Airport you need an extra ticket."),
            ),
            source = "https://www.bundesregierung.de/breg-de/aktuelles/deutschlandticket-2134074",
        ),
    )

    fun byId(id: String): Guide? = guides.firstOrNull { it.id == id }
}
