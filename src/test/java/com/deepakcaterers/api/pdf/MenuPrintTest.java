package com.deepakcaterers.api.pdf;

import static org.assertj.core.api.Assertions.assertThat;

import com.deepakcaterers.api.order.OrderDtos.FunctionResponse;
import com.deepakcaterers.api.order.OrderDtos.LineResponse;
import com.deepakcaterers.api.order.OrderDtos.Names;
import com.deepakcaterers.api.order.OrderDtos.OrderResponse;
import com.deepakcaterers.api.order.OrderDtos.PartyText;
import com.deepakcaterers.api.order.OrderDtos.SectionResponse;
import com.deepakcaterers.api.order.OrderStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class MenuPrintTest {

    static final Names AFTERNOON = new Names("બપોરે", "दोपहर", "Afternoon");
    static final Names MEAL = new Names("જમણવાર", "भोजन", "Meal");
    static final Names SWEET = new Names("સ્વીટ", "मिठाई", "Sweet");
    static final Names MAIN = new Names("મેન કોર્સ", "मेन कोर्स", "Main Course");

    static LineResponse line(String gu, String hi, String en, boolean live, boolean choice) {
        return new LineResponse(1L, new Names(gu, hi, en), live, choice, null);
    }

    static OrderResponse order() {
        FunctionResponse lunch = new FunctionResponse(LocalDate.of(2027, 2, 14), 2L, AFTERNOON, 2L, MEAL, null, 500, List.of(
                new SectionResponse(null, null, List.of(line("ચા-કોફી", null, "Tea-Coffee", false, false))),
                new SectionResponse(10L, SWEET, List.of(
                        line("મોહનથાળ", "मोहनथाल", "Mohanthal", true, false),
                        line("અંગુર રબડી", "अंगूर रबड़ी", null, false, false),
                        line("સીતાફળ બાસુંદી", "सीताफल बासुंदी", "Sitafal Basundi", false, true))),
                new SectionResponse(11L, MAIN, List.of(
                        line("રોટલી", "रोटी", "Roti", false, false), line("દાળ", "दाल", "Dal", false, false),
                        line("ભાત", "चावल", "Rice", false, false), line("પાપડ", "पापड़", "Papad", false, false)))));
        FunctionResponse own = new FunctionResponse(LocalDate.of(2027, 2, 15), null, null, 2L, MEAL,
                "પાટ નો સવાર નો નાસ્તો", 100, List.of());
        return new OrderResponse(1L, "DC-2027-0001", "Mewada Lalitbhai", "Deesa", "Rajpath", null,
                "શ્રી ગણેશાય નમઃ", null, new PartyText("મેવાડા લલીતભાઈ", "ડીસા", null),
                new PartyText(null, null, null), OrderStatus.DRAFT, 3, Instant.now(), Instant.now(), List.of(lunch, own));
    }

    @Test
    void gujarati() {
        MenuPrint p = MenuPrint.of(order(), PdfLanguage.GU);
        assertThat(p.invocation()).isEqualTo("શ્રી ગણેશાય નમઃ");
        assertThat(p.party()).isEqualTo(new MenuPrint.Party("મેવાડા લલીતભાઈ", "ડીસા", "Rajpath"));
        MenuPrint.Fn f = p.functions().getFirst();
        assertThat(f.heading()).isEqualTo("તા.14-02-2027 બપોરે જમણવાર");
        assertThat(f.persons()).isEqualTo("500 માણસો");
        assertThat(f.plain()).containsExactly("ચા-કોફી");
        assertThat(f.columns().get(0).getFirst().lines()).containsExactly("લાઈવ મોહનથાળ", "અંગુર રબડી / સીતાફળ બાસુંદી");
        assertThat(f.columns().get(1).getFirst().heading()).isEqualTo("મેન કોર્સ");
        // own heading replaces the occasion
        assertThat(p.functions().get(1).heading()).isEqualTo("તા.15-02-2027 પાટ નો સવાર નો નાસ્તો");
    }

    @Test
    void hindiAndEnglishFallBackToGujaratiOrTypedText() {
        MenuPrint hi = MenuPrint.of(order(), PdfLanguage.HI);
        assertThat(hi.invocation()).isEqualTo("श्री गणेशाय नमः");
        assertThat(hi.party().name()).isEqualTo("Mewada Lalitbhai"); // no Hindi version → as typed
        assertThat(hi.functions().getFirst().heading()).isEqualTo("दि.14-02-2027 दोपहर भोजन");
        assertThat(hi.functions().getFirst().persons()).isEqualTo("500 व्यक्ति");
        assertThat(hi.functions().getFirst().plain()).containsExactly("ચા-કોફી"); // no Hindi name → Gujarati

        MenuPrint en = MenuPrint.of(order(), PdfLanguage.EN);
        assertThat(en.invocation()).isEqualTo("Shree Ganeshay Namah");
        assertThat(en.functions().getFirst().heading()).isEqualTo("14-02-2027 Afternoon Meal");
        assertThat(en.functions().getFirst().columns().get(0).getFirst().lines())
                .containsExactly("Live Mohanthal", "અંગુર રબડી / Sitafal Basundi");
    }

    @Test
    void customInvocationIsPrintedAsTyped() {
        OrderResponse o = order();
        OrderResponse custom = new OrderResponse(o.id(), o.orderNo(), o.partyName(), o.locality(), o.venue(), o.mobile(),
                "જય શ્રી કૃષ્ણ", o.notes(), o.gu(), o.hi(), o.status(), o.version(), o.createdAt(), o.updatedAt(), o.functions());
        assertThat(MenuPrint.of(custom, PdfLanguage.EN).invocation()).isEqualTo("જય શ્રી કૃષ્ણ");
    }

    @Test
    void fileName() {
        assertThat(PdfService.fileName(order(), PdfLanguage.HI)).isEqualTo("DeepakCaterers_Mewada_Lalitbhai_14-02-2027_hi.pdf");
        OrderResponse o = order();
        OrderResponse gujaratiName = new OrderResponse(o.id(), o.orderNo(), "મેવાડા", null, null, null, null, null,
                null, null, o.status(), 0, null, null, o.functions());
        assertThat(PdfService.fileName(gujaratiName, PdfLanguage.GU)).isEqualTo("DeepakCaterers_DC-2027-0001_14-02-2027_gu.pdf");
    }
}
