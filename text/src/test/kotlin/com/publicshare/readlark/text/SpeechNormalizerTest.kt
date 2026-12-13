// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.text

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

/** U04 and F06-AT05: links say "link", reference marks go; numbers and abbreviations are spelled out. */
class SpeechNormalizerTest {
    private fun say(text: String) = SpeechNormalizer.normalize(SourcedText.of(text, 0, 0)).text

    @Test fun f06At05() = assertEquals("See link.", say("See https://example.com [12]."))

    @ParameterizedTest(name = "{0}")
    @CsvSource(
        delimiter = '|',
        quoteCharacter = '~',
        textBlock = """
        Read www.example.org/notes today.            | Read link today.
        Visit example.com.                           | Visit link.
        As shown [3, 4].                             | As shown.
        As shown [3-7] before.                       | As shown before.
        It works (Smith, 2020).                      | It works.
        It works (Jones et al., 2019; Lee and Park, 2021). | It works.
        It works (see Smith, 2020, p. 4).            | It works.
        Keep (this aside) here.                      | Keep (this aside) here.
        Dr. Hale and Mr. Lee met.                    | Doctor Hale and Mister Lee met.
        Ask the Dr.                                  | Ask the Dr.
        Use a tool, e.g. a hammer.                   | Use a tool, for example a hammer.
        Apples, pears, etc.                          | Apples, pears, et cetera.
        See Fig. 2 and Eq. 4.                        | See Figure two and Equation four.
        On p. 7 and pp. 9–12.                        | On page seven and pages nine to twelve.
        It is 12.5% higher.                          | It is twelve point five percent higher.
        It cost $5.                                  | It cost five dollars.
        It cost $1.                                  | It cost one dollar.
        It cost $2.50.                               | It cost two dollars and fifty cents.
        It cost £3.01.                               | It cost three pounds and one penny.
        A $4.2 million deal.                         | A four point two million dollars deal.
        In 1984 and 1905.                            | In nineteen eighty-four and nineteen oh five.
        In 2008 and 2024.                            | In two thousand eight and twenty twenty-four.
        From 1990–2000.                              | From nineteen ninety to two thousand.
        In the 1980s.                                | In the nineteen eighties.
        On the 1st, 2nd, 3rd and 22nd.               | On the first, second, third and twenty-second.
        At 3:30 or 10:00 or 7:05.                    | At three thirty or ten o'clock or seven oh five.
        It is 52 m and 1 kg.                         | It is fifty-two meters and one kilogram.
        It reached 38°C.                             | It reached thirty-eight degrees Celsius.
        Count 1,204,377.  | Count one million two hundred four thousand three hundred seventy-seven.
        Pi is 3.14.                                  | Pi is three point one four.
        It fell to -4.                               | It fell to minus four.
        Room No. 7 on Jan. 5.                        | Room number seven on January five.
        It is 1500 and 100 and 0.                    | It is fifteen hundred and one hundred and zero.
        • A bullet point.                            | A bullet point.
        It fell to -10°C.                            | It fell to minus ten degrees Celsius.
        Down -50% today.                             | Down minus fifty percent today.
        A loss of -$50.                              | A loss of minus fifty dollars.
        About -5 km away.                            | About minus five kilometers away.
        Up 1,000% now.                               | Up one thousand percent now.
        The 1,000th visitor.                         | The one thousandth visitor.
        Pages 1,000–2,000.                           | Pages one thousand to two thousand.
        It weighs 1,500 kg.                          | It weighs one thousand five hundred kilograms.
        It is 1,234.56 wide.          | It is one thousand two hundred thirty-four point five six wide.""",
    )
    fun normalizes(text: String, expected: String) = assertEquals(expected.trim(), say(text.trim()))
}
