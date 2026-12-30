package app.parsing.css.properties.shorthands

import app.parsing.css.properties.primitiveParsers.LengthParser
import app.parsing.css.properties.primitiveParsers.MathFunctionType

/**
 * True when one piece of a shorthand is a `<length-percentage>`: a number with any CSS unit, `0`, or a
 * math function that gives a length (`calc(1em + 2px)`). A shorthand has to tell its pieces apart
 * before the longhand parsers see them; a private list of units forgets the next unit.
 */
internal fun isLengthPiece(token: String): Boolean = LengthParser.parse(token, percentInMath = true) != null

/** The same, or a math function whose type the converter does not see through; it can be nothing but a size here. */
internal fun isLengthOrMath(token: String): Boolean = isLengthPiece(token) || MathFunctionType.isMathFunction(token)
