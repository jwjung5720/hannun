package app.hannun.feature.fixture

@Composable
fun GoodScreen() {
    Text(stringResource(R.string.home_start))
    Text(text = stringResource(R.string.rating_again))
    Text(text = "")
    Icon(painter = painter, contentDescription = null)
    Text(korean.text, fontFamily = KoreanFont)
}
