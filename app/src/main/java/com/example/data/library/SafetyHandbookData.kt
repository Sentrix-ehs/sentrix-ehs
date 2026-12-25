package com.example.data.library

data class HandbookPage(
    val pageNumber: Int,
    val title: String,
    val bullets: List<String>
)

object SafetyHandbookData {
    val pages: List<HandbookPage> = listOf(
        HandbookPage(1, "Safety Handbook Cover", listOf("Site Safety Handbook — Quick Field Reference for Employees, Contractors, and Visitors.")),
        HandbookPage(2, "Introduction", listOf(
            "All work must be performed in the safest manner possible in compliance with governing safety regulations.",
            "Accidents are preventable — THINK SAFETY and WORK SAFELY as a daily routine."
        )),
        HandbookPage(3, "EHS Policy & Safety Stand", listOf(
            "Commitment to an incident- and injury-free workplace.",
            "Respect and protection for both people and the environment.",
            "Safety Stand: Everyone returns home, safe and well every day."
        )),
        HandbookPage(4, "Employee Roles & Responsibilities", listOf(
            "Observe all EHS requirements and report non-compliance immediately.",
            "Wear required PPE, maintain tools, attend EHS training & Toolbox Talks.",
            "Report all injuries, near misses, and accidents immediately. Do not use mobile phones while walking or working. Ask when in Doubt."
        )),
        HandbookPage(5, "Smoking, Gutkha & Alcohol — Strictly Prohibited", listOf(
            "No smoking on site at all times; chewing gutkha/tobacco and spitting strictly prohibited.",
            "Anyone under alcohol or illicit drug influence is removed immediately and permanently barred."
        )),
        HandbookPage(6, "Mobile Usage Safety", listOf(
            "Never walk, work at height, or operate machinery while using a mobile phone.",
            "Move to a designated safe location before answering urgent calls."
        )),
        HandbookPage(7, "Permit to Work (PTW)", listOf(
            "Valid signed Permit to Work & JSA mandatory before starting non-routine or high-risk activities.",
            "Display PTW at the workpoint and close out properly after housekeeping."
        )),
        HandbookPage(8, "Barricades & Signs", listOf(
            "Barricades protect personnel from hazards and prevent trespassing into active zones.",
            "Observe and comply with all warning and mandatory signage on site."
        )),
        HandbookPage(9, "Openings & Cutouts", listOf(
            "Never leave floor or ceiling openings unprotected; report immediately to supervisor.",
            "Cover, hard-barricade, and post warning notices at all openings, edges, and excavations."
        )),
        HandbookPage(10, "Personal Protective Equipment (PPE)", listOf(
            "Helmet with chin strap, Reflective Vest, and Steel-Toe Safety Shoes are mandatory on site.",
            "Keep PPE clean, inspect daily, and replace defective PPE immediately."
        )),
        HandbookPage(11, "Job-Specific PPE", listOf(
            "Match specialized PPE to task hazards: Face shield for grinding, welding hood for hot work, earplugs for >85 dBA noise, splash goggles for chemicals."
        )),
        HandbookPage(12, "Hand Gloves Selection Matrix (7 Types)", listOf(
            "1. PVC & Rubber: Acids, solvents, refueling, concrete.  2. Neoprene & Nitrile: Caustics, detergents.",
            "3. Cotton: Ladder handrails.  4. Cut-Resistant Latex: Rebar, sharp edges, scaffolds.",
            "5. Welders Leather: Hot work/rigging.  6. Heavy Rubber: HV Electrical.  7. NDJ S2: Glass, bricks, sheet metal."
        )),
        HandbookPage(13, "Fall Protection — Safety Harness", listOf(
            "Use and anchor full-body safety harness when working at height >= 1.8 m.",
            "6-Step Donning: Shake out -> Undo buckles -> Don & adjust shoulders -> Connect legs -> Connect chest -> Final snug fit."
        )),
        HandbookPage(14, "Work at Heights", listOf(
            "100% fall protection with double lanyard, shock absorber & auto-lock carabiner at >= 1.8 m.",
            "Ensure guardrails, toe boards, overhead anchorage, and tool lanyards; never place tools near edges."
        )),
        HandbookPage(15, "Ladder Safety", listOf(
            "Inspect ladder condition before use; vertical length must not exceed 3 m.",
            "Have someone hold the base firmly; never stand or work on the last 3 rungs."
        )),
        HandbookPage(16, "Scaffold Safety", listOf(
            "Only qualified scaffolders erect/dismantle; Safety Officer inspects. Follow Red/Green Scafftag.",
            "Lock mobile scaffold wheels; anchor harness to rigid point where possible; never push an occupied scaffold."
        )),
        HandbookPage(17, "Electrical Safety", listOf(
            "Use industrial sockets with ELCB only — NO domestic plugs or connectors.",
            "Elevate cables >= 2.5 m on insulated hooks/stands; never lay on ground or metal.",
            "Tag defective cords Out of Service; only qualified electricians service electrical boards."
        )),
        HandbookPage(18, "Machinery & Equipment Safety", listOf(
            "Only trained authorized operators may run machinery; keep all guards and interlocks intact."
        )),
        HandbookPage(19, "Hot Works — Welding & Gas Cutting", listOf(
            "Cover immovable equipment/flammables with fire blankets; chain gas cylinders upright.",
            "Test gas hoses with soap water ONLY; install flashback arrestors at BOTH torch and cylinder ends; keep extinguisher standby."
        )),
        HandbookPage(20, "Safe Use of Power Tools", listOf(
            "Authorize operators, inspect daily, keep guards fitted, ensure grounded/double-insulated 3-prong cords.",
            "Never operate electric tools standing in water; qualified technicians only for repairs."
        )),
        HandbookPage(21, "Safe Use of Hand Tools", listOf(
            "Inspect before use; keep impact tools free of mushroomed heads and wooden handles free of cracks.",
            "Never use sprung wrenches; wear eye protection and leather/cut-resistant gloves."
        )),
        HandbookPage(22, "Manual Handling (7 Steps)", listOf(
            "1. Plan the lift  2. Adopt good posture (bend knees)  3. Get a firm grip  4. Do not jerk",
            "5. Move your feet (don't twist spine)  6. Keep load close  7. Release smoothly; team-lift heavy items."
        )),
        HandbookPage(23, "Mechanical Handling & Crane Lifts", listOf(
            "Confirm load weight (never assume), compact ground, check sling color codes & edge softeners.",
            "Barricade lift zone, never lift over people, use minimum 2 tag lines, follow ONE qualified signalman only."
        )),
        HandbookPage(24, "Lifting Tackles & SWL Compliance", listOf(
            "All chains, ropes, slings, and lifting machines must be thoroughly examined & load-tested by a competent person.",
            "Never exceed Safe Working Load (SWL), which must be plainly marked on all lifting gear."
        )),
        HandbookPage(25, "Chemical Safety", listOf(
            "Never touch chemicals with bare hands; display MSDS/SDS prominently at workpoint.",
            "Keep flammable drums upright on drip trays; on splash, flush immediately at nearest shower/eyewash."
        )),
        HandbookPage(26, "Material Storage", listOf(
            "Stack materials >= 150 mm above ground in cordoned, signed zones.",
            "Tie and wedge stacked pipes and cable drums to prevent roll-over; avoid excessive inventory."
        )),
        HandbookPage(27, "Housekeeping", listOf(
            "Keep work area and walkways clean at all times — never scatter tools or materials.",
            "Perform housekeeping after each job AND 30 minutes before end of work."
        )),
        HandbookPage(28, "Fire Prevention & Control", listOf(
            "Eliminate ignition hazards, position welding/generators safely, keep extinguishers unobstructed and inspected.",
            "Operate extinguishers using PASS (Pull, Aim, Squeeze, Sweep) only if trained and safe."
        )),
        HandbookPage(29, "Emergency Response", listOf(
            "Know site emergency siren signals (3x wailing 10s ON/5s OFF; All-Clear 60s continuous) and nearest Assembly Point.",
            "Evacuate calmly without lifts; move upwind for gas leaks and wait for All-Clear."
        )),
        HandbookPage(30, "Zero-Incident Pledge", listOf(
            "Start Safe, Work Safe, Finish Safe — report every unsafe condition and exercise Stop Work Authority whenever safety is in doubt."
        ))
    )
}
