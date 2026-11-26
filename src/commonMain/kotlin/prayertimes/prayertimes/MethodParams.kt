package prayertimes.prayertimes

data class MethodParams(

    val fajrMethod: CalcMethod,
    val fajrValue: Double,
    val asrMethod: CalcMethod,
    val asrValue: Int,
    val maghribMethod: CalcMethod,
    val maghribValue: Double,
    val ishaMethod: CalcMethod,
    val ishaValue: Double,
    /** The methods file's "extension" name: a second pass the library applies after the regular times; null = none, an unknown name is ignored. */
    val extension: String? = null,

) {
    companion object {
        val Default = MethodParams(
            fajrMethod = CalcMethod.Angle,
            fajrValue = 18.0,
            asrMethod = CalcMethod.Angle,
            asrValue = 1,
            maghribMethod = CalcMethod.Minutes,
            maghribValue = 0.0,
            ishaMethod = CalcMethod.Angle,
            ishaValue = 15.0,
        )
        val ISNA = MethodParams(
            fajrMethod = CalcMethod.Angle,
            fajrValue = 15.0,
            asrMethod = CalcMethod.Angle,
            asrValue = 1,
            maghribMethod = CalcMethod.Minutes,
            maghribValue = 2.0,
            ishaMethod = CalcMethod.Angle,
            ishaValue = 15.0
        )
        val UMD = MethodParams(
            fajrMethod = CalcMethod.Angle,
            fajrValue = 15.0,
            asrMethod = CalcMethod.Angle,
            asrValue = 2,
            maghribMethod = CalcMethod.Minutes,
            maghribValue = 2.0,
            ishaMethod = CalcMethod.Angle,
            ishaValue = 15.0
        )
    }
}