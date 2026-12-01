/*

   See the NOTICE file distributed with this work for additional
   information regarding copyright ownership.

   Licensed under the Apache License, Version 2.0 (the "License");
   you may not use this file except in compliance with the License.
   You may obtain a copy of the License at

       http://www.apache.org/licenses/LICENSE-2.0

   Unless required by applicable law or agreed to in writing, software
   distributed under the License is distributed on an "AS IS" BASIS,
   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
   See the License for the specific language governing permissions and
   limitations under the License.

 */
package io.sf.carte.echosvg.transcoder.util;

import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.w3c.css.om.unit.CSSUnit;
import org.w3c.dom.Attr;
import org.w3c.dom.DOMException;
import org.w3c.dom.Document;
import org.w3c.dom.DocumentType;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.Text;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.XMLReader;

import io.sf.carte.doc.agent.DeviceFactory;
import io.sf.carte.doc.dom.CSSDOMImplementation;
import io.sf.carte.doc.dom.DOMDocument;
import io.sf.carte.doc.dom.DOMElement;
import io.sf.carte.doc.dom.DOMNode;
import io.sf.carte.doc.dom.XMLDocumentBuilder;
import io.sf.carte.doc.style.css.BoxValues;
import io.sf.carte.doc.style.css.CSSCanvas;
import io.sf.carte.doc.style.css.CSSColor;
import io.sf.carte.doc.style.css.CSSColorMixFunction;
import io.sf.carte.doc.style.css.CSSColorValue;
import io.sf.carte.doc.style.css.CSSComputedProperties;
import io.sf.carte.doc.style.css.CSSDocument;
import io.sf.carte.doc.style.css.CSSMediaException;
import io.sf.carte.doc.style.css.CSSTypedValue;
import io.sf.carte.doc.style.css.CSSValue;
import io.sf.carte.doc.style.css.CSSValue.CssType;
import io.sf.carte.doc.style.css.CSSValue.Type;
import io.sf.carte.doc.style.css.ColorSpace;
import io.sf.carte.doc.style.css.DeclarationFormattingContext;
import io.sf.carte.doc.style.css.RGBAColor;
import io.sf.carte.doc.style.css.StyleDatabase;
import io.sf.carte.doc.style.css.StyleFormattingContext;
import io.sf.carte.doc.style.css.StyleFormattingFactory;
import io.sf.carte.doc.style.css.awt.AWTHelper;
import io.sf.carte.doc.style.css.nsac.ArgumentCondition;
import io.sf.carte.doc.style.css.nsac.CombinatorCondition;
import io.sf.carte.doc.style.css.nsac.CombinatorSelector;
import io.sf.carte.doc.style.css.nsac.Condition;
import io.sf.carte.doc.style.css.nsac.ConditionalSelector;
import io.sf.carte.doc.style.css.nsac.LexicalUnit;
import io.sf.carte.doc.style.css.nsac.Selector;
import io.sf.carte.doc.style.css.nsac.SelectorList;
import io.sf.carte.doc.style.css.om.AbstractCSSCanvas;
import io.sf.carte.doc.style.css.om.AbstractStyleDatabase;
import io.sf.carte.doc.style.css.om.ColorDeclarationFormattingContext;
import io.sf.carte.doc.style.css.om.ComputedCSSStyle;
import io.sf.carte.doc.style.css.om.DefaultStyleFormattingContext;
import io.sf.carte.doc.style.css.property.ColorIdentifiers;
import io.sf.carte.doc.style.css.property.NumberValue;
import io.sf.carte.doc.style.css.property.StyleValue;
import io.sf.carte.doc.style.css.property.ValueFactory;
import io.sf.carte.doc.xml.dtd.DefaultEntityResolver;
import io.sf.carte.echosvg.anim.dom.SVG12DOMImplementation;
import io.sf.carte.echosvg.anim.dom.SVGDOMImplementation;
import io.sf.carte.echosvg.anim.dom.SVGOMSVGElement;
import io.sf.carte.echosvg.transcoder.DefaultErrorHandler;
import io.sf.carte.echosvg.transcoder.ErrorHandler;
import io.sf.carte.echosvg.transcoder.SVGAbstractTranscoder;
import io.sf.carte.echosvg.transcoder.Transcoder;
import io.sf.carte.echosvg.transcoder.TranscoderException;
import io.sf.carte.echosvg.transcoder.TranscoderInput;
import io.sf.carte.echosvg.transcoder.TranscoderOutput;
import io.sf.carte.echosvg.transcoder.TranscodingHints;
import io.sf.carte.echosvg.transcoder.image.ImageTranscoder;
import io.sf.carte.echosvg.transcoder.image.PNGTranscoder;
import io.sf.carte.echosvg.transcoder.impl.TranscoderSizingHelper;
import io.sf.carte.echosvg.util.CSSConstants;
import io.sf.carte.echosvg.util.ParsedURL;
import io.sf.carte.echosvg.util.SVG12Constants;
import io.sf.carte.echosvg.util.SVGConstants;
import io.sf.carte.util.SimpleWriter;
import io.sf.carte.util.agent.AgentUtil;

/**
 * Utility for transcoding documents that use modern CSS, bypassing the EchoSVG
 * style computations.
 * 
 * <p>
 * To obtain the best results, your document should define style properties in a
 * style sheet or the {@code style} attribute, instead of using style-like
 * attributes like {@code font-size}.
 * </p>
 * <p>
 * For example it is preferable:
 * </p>
 * <code>
 * &lt;text style="font-size: 20px;"&gt;
 * </code>
 * <p>
 * to:
 * </p>
 * <code>
 * &lt;text font-size="20"&gt;
 * </code>
 * <h2>Supported CSS</h2>
 * <p>
 * Modern CSS is allowed, with most of the following specifications being
 * supported:
 * </p>
 * <ul>
 * <li>Selectors Level 4.</li>
 * <li>Values and Units Level 4 ({@code calc()}, viewport-based units).</li>
 * <li>Values and Units Level 5 (advanced {@code attr()}).</li>
 * <li>Color Level 4 ({@code color(display-p3 -0.61 1.09 -0.22)}).</li>
 * <li>Custom properties Level 1 ({@code var()}).</li>
 * <li>Properties and Values API Level 1 ({@code @property} rule).</li>
 * <li>Media Queries Level 4
 * ({@code @media screen and (400px <= width <= 700px)}).</li>
 * <li>Conditional Rules Level 3 ({@code @supports (color: lch(45% 30 60))}).
 * </li>
 * </ul>
 * <h3>Configuring for Media Queries</h3>
 * <p>
 * Media Queries use the SVG viewport dimensions by default, but you can set the
 * dimensions used by queries by setting the
 * {@link SVGAbstractTranscoder#KEY_WIDTH} and
 * {@link SVGAbstractTranscoder#KEY_HEIGHT} transcoding hints. And the target
 * medium ({@code screen}, {@code print}, etc.) can be set via the
 * {@link SVGAbstractTranscoder#KEY_MEDIA} hint.
 * </p>
 * <p>
 * For example:
 * </p>
 * 
 * <pre>
   Transcoder transcoder = new PNGTranscoder();

   CSSTranscodingHelper helper = new CSSTranscodingHelper(transcoder);

   helper.getTranscoder().addTranscodingHint(SVGAbstractTranscoder.KEY_MEDIA, "screen");
   helper.getTranscoder().addTranscodingHint(SVGAbstractTranscoder.KEY_WIDTH, 450);
   helper.getTranscoder().addTranscodingHint(SVGAbstractTranscoder.KEY_HEIGHT, 500);

   String uri = "https://www.example.com/my_image.svg";
   java.io.Reader re = ... [SVG document reader]
   java.io.OutputStream os = ... [where to write the image]

   TranscoderOutput dst = new TranscoderOutput(os);

   helper.transcode(re, uri, dst, null);
 * </pre>
 * 
 * <h3>Dark Mode</h3>
 * <p>
 * Dark Mode can be enabled with {@link #setDarkMode(boolean)}.
 * </p>
 * 
 * <h2>Rendering SVG inside HTML</h2>
 * <p>
 * You can also render {@code <svg>} elements that are located inside an HTML
 * document. By default, the first {@code <svg>} element (in document order)
 * will be used, but you can point to a specific one using a CSS selector. For
 * example:
 * </p>
 * 
 * <pre>
 * helper.transcode(re, uri, dst, "#mySvg");
 * </pre>
 * 
 * <p>
 * And instead of the default XML parser (perfectly valid for XHTML) you can use
 * an HTML one. For example, to use the validator.nu HTML parser (one of the
 * parsers used by the Firefox browser):
 * </p>
 * 
 * <pre>
 * HtmlParser parser = new HtmlParser(XmlViolationPolicy.ALTER_INFOSET);
 * parser.setCommentPolicy(XmlViolationPolicy.ALLOW);
 * parser.setXmlnsPolicy(XmlViolationPolicy.ALLOW);
 * helper.setXMLReader(parser);
 * helper.setHTMLEmbedding(true);
 * </pre>
 * <p>
 * Note that calling {@link #setHTMLEmbedding(boolean)} is not required if the
 * document {@code uri} ends with {@code .html}.
 * </p>
 * 
 * <h2>Foreign Elements</h2>
 * <p>
 * The processing of foreign elements is performed via SVG 1.2 features.
 * Therefore, if a document contains foreign elements the {@code <svg>} element
 * should either not have a {@code version} attribute, or that attribute's value
 * must be {@code 1.2} or {@code 2}.
 * </p>
 */
public class CSSTranscodingHelper {

	private static final Set<String> noStyle;

	static {
		// Do not compute styles for the following elements
		final String[] noStArray = { "style", "script", "base", "link", "head", "title", "meta" };

		noStyle = new HashSet<>(noStArray.length);
		Collections.addAll(noStyle, noStArray);
	}

	/**
	 * The transcoder.
	 */
	private final Transcoder transcoder;

	/**
	 * dark mode initial value for the CSS {@code color} property.
	 */
	private static final CSSTypedValue darkmodeInitialColor = (CSSTypedValue) new ValueFactory()
			.parseProperty("#fff");

	/**
	 * Toggle for HTML processing.
	 */
	private boolean htmlEmbed = false;

	/**
	 * Optional {@code XMLReader}.
	 */
	private XMLReader xmlReader = null;

	/**
	 * Constructs a helper for transcoding to PNG.
	 */
	public CSSTranscodingHelper() {
		this(new PNGTranscoder());
	}

	/**
	 * Constructs a helper for transcoding with the given transcoder.
	 * 
	 * @param trans the transcoder.
	 */
	public CSSTranscodingHelper(Transcoder trans) {
		this.transcoder = trans;
	}

	/**
	 * Enables or disables dark mode.
	 * <p>
	 * This method just sets the
	 * {@link SVGAbstractTranscoder#KEY_PREFERS_COLOR_SCHEME
	 * KEY_PREFERS_COLOR_SCHEME} transcoding hint.
	 * </p>
	 * 
	 * @param darkMode if {@code true}, dark mode will be enabled.
	 */
	public void setDarkMode(boolean darkMode) {
		String pcs;
		if (darkMode) {
			pcs = "dark";
		} else {
			pcs = "light";
		}
		this.transcoder.addTranscodingHint(SVGAbstractTranscoder.KEY_PREFERS_COLOR_SCHEME, pcs);
	}

	/**
	 * Enables or disables the processing of HTML.
	 * <p>
	 * It is useful for svg images embedded in HTML documents. With HTML-specific
	 * processing, {@code <svg>} elements are automatically put in its own namespace
	 * (XHTML documents do this explicitly).
	 * </p>
	 * <p>
	 * If the document {@code uri} ends with {@code .html}, HTML processing is
	 * enabled automatically.
	 * </p>
	 * <p>
	 * To parse arbitrary HTML you may want to set an actual HTML parser with
	 * {@link #setXMLReader(XMLReader)}.
	 * </p>
	 * 
	 * @param htmlEmbed {@code true} to enable HTML processing.
	 */
	public void setHTMLEmbedding(boolean htmlEmbed) {
		this.htmlEmbed = htmlEmbed;
	}

	/**
	 * Get the transcoder.
	 * 
	 * @return the transcoder.
	 */
	public Transcoder getTranscoder() {
		return transcoder;
	}

	/**
	 * Set the {@code XMLReader} to be used when parsing.
	 * <p>
	 * If no {@code XMLReader} is set, one will be created by the
	 * {@code SAXParserFactory}.
	 * </p>
	 * <p>
	 * For example, to use the validator.nu HTML parser:
	 * </p>
	 * 
	 * <pre>
	 * HtmlParser parser = new HtmlParser(XmlViolationPolicy.ALTER_INFOSET);
	 * parser.setCommentPolicy(XmlViolationPolicy.ALLOW);
	 * parser.setXmlnsPolicy(XmlViolationPolicy.ALLOW);
	 * helper.setXMLReader(parser);
	 * </pre>
	 * 
	 * @param xmlReader the XMLReader.
	 */
	public void setXMLReader(XMLReader xmlReader) {
		this.xmlReader = xmlReader;
	}

	/**
	 * Transcode a SVG document styled with CSS 3 using the given transcoder.
	 * 
	 * <p>
	 * This method attempts to convert advanced CSS into something that EchoSVG can
	 * understand. It may or may not succeed.
	 * </p>
	 * <p>
	 * If the {@code input} contains a {@code Reader} or a stream, it is closed. The
	 * reason is that this method was created to address a specific use case where
	 * it is called from a method that does not know what the input object has, and
	 * that does other things before returning. But that use case was a bad idea so
	 * this method is now deprecated.
	 * </p>
	 * 
	 * @param input    the transcoder input document. If its {@code URI} (or the
	 *                 {@code documentURI} of the document) ends with {@code .html},
	 *                 HTML processing is enabled.
	 * @param output   the {@code TranscoderOutput} to write the result.
	 * @param selector the selector to find the topmost {@code svg} element
	 *                 containing the subtree to be transcoded. If {@code null}, it
	 *                 is assumed that it is the document element (the whole
	 *                 document being a SVG document). If not {@code null}, HTML
	 *                 processing is used.
	 * 
	 * @throws TranscoderException      If an error occured while transcoding.
	 * @throws IOException              If any I/O error occurs.
	 * @throws NullPointerException     If {@code input} is {@code null}.
	 * @throws IllegalArgumentException If the {@code input} contains no input
	 *                                  sources.
	 * @deprecated use {@link #transcode(TranscoderInput, TranscoderOutput)}
	 */
	@Deprecated
	public void transcode(TranscoderInput input, TranscoderOutput output, String selector)
			throws TranscoderException, IOException {
		XMLReader oldXmlReader = xmlReader;

		XMLReader inpXmlReader = input.getXMLReader();
		if (inpXmlReader != null) {
			xmlReader = input.getXMLReader();
		}

		try {
			Document doc = input.getDocument();
			if (doc != null) {
				if (doc.getDocumentURI() == null) {
					doc.setDocumentURI(input.getURI());
				}
				transcodeDocument(doc, output, selector);
				return;
			}
		} finally {
			if (inpXmlReader != null) {
				xmlReader = oldXmlReader;
			}
		}

		final Reader reader = input.getReader();
		try {
			if (reader != null) {
				transcode(reader, input.getURI(), output, selector);
				return;
			}
		} finally {
			if (inpXmlReader != null) {
				xmlReader = oldXmlReader;
			}
			if (reader != null) {
				try {
					reader.close();
				} catch (IOException e) {
				}
			}
		}

		InputStream is = input.getInputStream();
		try {
			if (is != null) {
				InputStreamReader re;
				if (input.getEncoding() != null) {
					re = new InputStreamReader(is, input.getEncoding());
				} else {
					re = new InputStreamReader(is);
				}
				transcode(re, input.getURI(), output, selector);
				return;
			}
		} finally {
			if (inpXmlReader != null) {
				xmlReader = oldXmlReader;
			}
			if (is != null) {
				try {
					is.close();
				} catch (IOException e) {
				}
			}
		}

		try {
			if (input.getURI() == null) {
				throw new IllegalArgumentException("No inputs found.");
			}
			transcode(null, input.getURI(), output, selector);
		} finally {
			if (inpXmlReader != null) {
				xmlReader = oldXmlReader;
			}
		}
	}

	/**
	 * Transcode a SVG document styled with CSS 3 using the given transcoder.
	 * 
	 * <p>
	 * This method attempts to convert advanced CSS into something that EchoSVG can
	 * understand. It may or may not succeed.
	 * </p>
	 * <p>
	 * Streams inside {@code input} or {@code output} aren't closed.
	 * </p>
	 * 
	 * @param input  the transcoder input document. If its {@code URI} (or the
	 *               {@code documentURI} of the document) ends with {@code .html},
	 *               HTML processing is enabled.
	 * @param output the {@code TranscoderOutput} to write the result.
	 * 
	 * @throws TranscoderException      If an error occured while transcoding.
	 * @throws IOException              If any I/O error occurs.
	 * @throws NullPointerException     If {@code input} is {@code null}.
	 * @throws IllegalArgumentException If the {@code input} contains no input
	 *                                  sources.
	 */
	public void transcode(TranscoderInput input, TranscoderOutput output)
			throws TranscoderException, IOException {
		XMLReader oldXmlReader = xmlReader;

		XMLReader inpXmlReader = input.getXMLReader();
		if (inpXmlReader != null) {
			xmlReader = input.getXMLReader();
		}

		try {
			Document doc = input.getDocument();
			if (doc != null) {
				if (doc.getDocumentURI() == null) {
					doc.setDocumentURI(input.getURI());
				}
				transcodeDocument(doc, output, null);
				return;
			}

			final Reader reader = input.getReader();
			if (reader != null) {
				transcode(reader, input.getURI(), output, null);
				return;
			}

			InputStream is = input.getInputStream();
			if (is != null) {
				InputStreamReader re;
				if (input.getEncoding() != null) {
					re = new InputStreamReader(is, input.getEncoding());
				} else {
					re = new InputStreamReader(is);
				}
				transcode(re, input.getURI(), output, null);
				return;
			}
			if (input.getURI() == null) {
				throw new IllegalArgumentException("No inputs found.");
			}
			transcode(null, input.getURI(), output, null);
		} finally {
			if (inpXmlReader != null) {
				xmlReader = oldXmlReader;
			}
		}
	}

	/**
	 * Transcode a SVG document styled with CSS 3 using the given transcoder.
	 * <p>
	 * This method attempts to convert advanced CSS into something that EchoSVG can
	 * understand. It may or may not succeed.
	 * </p>
	 * 
	 * @param reader      the {@code Reader} containing the character stream of the
	 *                    SVG document.
	 * @param documentURI the URI of the document. If the URI ends with
	 *                    {@code .html}, HTML processing is enabled.
	 * @param out         the stream to write the result.
	 * 
	 * @throws TranscoderException If an error occured while transcoding.
	 * @throws IOException         If any I/O error occurs.
	 */
	public void transcode(Reader reader, String documentURI, OutputStream out)
			throws TranscoderException, IOException {
		TranscoderOutput output = new TranscoderOutput(out);
		transcode(reader, documentURI, output, null);
	}

	/**
	 * Transcode a SVG document styled with CSS 3 using the given transcoder.
	 * 
	 * <p>
	 * This method attempts to convert advanced CSS into something that EchoSVG can
	 * understand. It may or may not succeed.
	 * </p>
	 * 
	 * @param reader      the {@code Reader} containing the character stream of the
	 *                    document that contains the SVG tree. If {@code null}, the
	 *                    document shall be read from the {@code documentURI}.
	 * @param documentURI the URI of the document. If the URI ends with
	 *                    {@code .html}, HTML processing is enabled.
	 * @param output      the {@code TranscoderOutput} to write the result.
	 * @param selector    the selector to find the topmost {@code svg} element
	 *                    containing the subtree to be transcoded. If {@code null},
	 *                    it is assumed that it is the document element (the whole
	 *                    document being a SVG document). If not {@code null}, HTML
	 *                    processing is used.
	 * 
	 * @throws TranscoderException If an error occured while transcoding.
	 * @throws IOException         If any I/O error occurs.
	 */
	public void transcode(Reader reader, String documentURI, TranscoderOutput output,
			String selector) throws TranscoderException, IOException {
		// Obtain a DOM implementation with modern CSS support
		CSSDOMImplementation impl = createCSSDOMImplementation();

		// The DocumentBuilder
		XMLDocumentBuilder builder = new XMLDocumentBuilder(impl);
		builder.setEntityResolver(new DefaultEntityResolver());
		builder.getSAXParserFactory().setXIncludeAware(true);
		builder.setXMLReader(xmlReader);

		if (htmlEmbed || selector != null
				|| (documentURI != null && documentURI.endsWith(".html"))) {
			// Prepare builder to process HTML
			builder.setHTMLProcessing(true);
		}

		// Parse
		InputSource source = new InputSource(reader);
		source.setSystemId(documentURI);
		DOMDocument document;
		try {
			document = (DOMDocument) builder.parse(source);
		} catch (SAXException e) {
			throw new TranscoderException(e);
		}

		transcodeDOMDocument(document, output, selector);
	}

	private CSSDOMImplementation createCSSDOMImplementation() {
		// Instantiate a DOM implementation that has modern CSS support
		CSSDOMImplementation impl = new CSSDOMImplementation();
		// Serialize colors to sRGB if in gamut, a98/display-p3 otherwise
		impl.setStyleFormattingFactory(new StyleFormattingFactory() {

			/**
			 * Maximum number of fraction digits when serializing a color component.
			 */
			private static final int COMP_MAX_FRACTION_DIGITS = 8;

			@Override
			public StyleFormattingContext createStyleFormattingContext() {
				return new DefaultStyleFormattingContext();
			}

			@Override
			public DeclarationFormattingContext createComputedStyleFormattingContext() {
				return new ColorDeclarationFormattingContext() {

					private static final long serialVersionUID = 1L;

					@Override
					protected void writeColor(SimpleWriter wri, String propertyName, CSSColorValue value)
							throws IOException {
						try {
							serializeColor(wri, value);
						} catch (DOMException e) {
							super.writeColor(wri, propertyName, value);
						}
					}

					@Override
					protected void writeColorMix(SimpleWriter wri, String propertyName,
						CSSColorMixFunction value)
							throws IOException {
						try {
							serializeColor(wri, value);
						} catch (DOMException e) {
							super.writeColorMix(wri, propertyName, value);
						}
						super.writeColorMix(wri, propertyName, value);
					}

					private void serializeColor(SimpleWriter wri, CSSColorValue value)
							throws DOMException, IOException {
						CSSColor color = value.getColor();
						if (color == null) {
							// color-mix() failed
							throw new DOMException(DOMException.INVALID_ACCESS_ERR,
									"Color interpolation failed.");
						}
						if (color.isInGamut(ColorSpace.srgb)) {
							RGBAColor rgb = value.toRGBColor();
							setComponentsMaximumFractionDigits(rgb, COMP_MAX_FRACTION_DIGITS);
							wri.write(rgb.toString());
						} else {
							// Convert to a color space with a gamut not too big
							//
							// Let reasonably small color spaces (A98, p3) pass through
							String space = color.getColorSpace();
							if (!ColorSpace.a98_rgb.equals(space)) {
								// Use p3 unless out of gamut for p3 but not for A98
								if (!color.isInGamut(ColorSpace.display_p3) &&
										color.isInGamut(ColorSpace.a98_rgb)) {
									space = ColorSpace.a98_rgb;
								} else {
									space = ColorSpace.display_p3;
								}
							}
							CSSColor colorp = color.toColorSpace(space);
							setComponentsMaximumFractionDigits(colorp, COMP_MAX_FRACTION_DIGITS);
							wri.write(colorp.toString());
						}
					}

					private void setComponentsMaximumFractionDigits(CSSColor color, int maxFractionDigits) {
						((NumberValue) color.item(1)).setMaximumFractionDigits(maxFractionDigits);
						((NumberValue) color.item(2)).setMaximumFractionDigits(maxFractionDigits);
						((NumberValue) color.item(3)).setMaximumFractionDigits(maxFractionDigits);
					}

					@Override
					protected void writeMinifiedColor(SimpleWriter wri, String propertyName,
						CSSColorValue value)
							throws IOException {
						try {
							serializeColorMinified(wri, value);
						} catch (DOMException e) {
							super.writeMinifiedColor(wri, propertyName, value);
						}
					}

					@Override
					protected void writeMinifiedColorMix(SimpleWriter wri, String propertyName,
							CSSColorMixFunction value) throws IOException {
						try {
							serializeColorMinified(wri, value);
						} catch (DOMException e) {
							super.writeMinifiedColorMix(wri, propertyName, value);
						}
					}

					private void serializeColorMinified(SimpleWriter wri, CSSColorValue value)
							throws DOMException, IOException {
						CSSColor color = value.getColor();
						if (color == null) {
							// color-mix() failed
							throw new DOMException(DOMException.INVALID_ACCESS_ERR,
									"Color interpolation failed.");
						}
						if (color.isInGamut(ColorSpace.srgb)) {
							RGBAColor rgb = value.toRGBColor();
							setComponentsMaximumFractionDigits(rgb, COMP_MAX_FRACTION_DIGITS);
							wri.write(rgb.toMinifiedString());
						} else {
							// Convert to a color space with a gamut not too big
							//
							// Let reasonably small color spaces (A98, p3) pass through
							String space = color.getColorSpace();
							if (!ColorSpace.a98_rgb.equals(space)) {
								// Use p3 unless out of gamut for p3 but not for A98
								if (!color.isInGamut(ColorSpace.display_p3) &&
										color.isInGamut(ColorSpace.a98_rgb)) {
									space = ColorSpace.a98_rgb;
								} else {
									space = ColorSpace.display_p3;
								}
							}
							CSSColor colorp = color.toColorSpace(space);
							setComponentsMaximumFractionDigits(colorp, COMP_MAX_FRACTION_DIGITS);
							wri.write(colorp.toMinifiedString());
						}
					}

				};
			}

		});

		return impl;
	}

	/**
	 * Transcode a SVG document styled with CSS 3 using the given transcoder.
	 * 
	 * <p>
	 * This method attempts to convert advanced CSS into something that EchoSVG can
	 * understand. It may or may not succeed.
	 * </p>
	 * 
	 * @param document the input document. If its {@code documentURI} ends with
	 *                 {@code .html}, HTML processing is enabled.
	 * @param output   the {@code TranscoderOutput} to write the result.
	 * @param selector the selector to find the topmost {@code svg} element
	 *                 containing the subtree to be transcoded. If {@code null}, it
	 *                 is assumed that it is the document element (the whole
	 *                 document being a SVG document). If not {@code null}, HTML
	 *                 processing is used.
	 * 
	 * @throws TranscoderException      If an error occured while transcoding.
	 * @throws IOException              If any I/O error occurs.
	 * @throws NullPointerException     If {@code document} is {@code null}.
	 * @throws IllegalArgumentException If the document contains no elements.
	 */
	public void transcodeDocument(Document document, TranscoderOutput output, String selector)
			throws TranscoderException, IOException {
		DOMDocument cssDocument;

		if (document instanceof DOMDocument) {
			cssDocument = (DOMDocument) document;
		} else {
			// Get the document element
			Element inputDocElm = document.getDocumentElement();
			if (inputDocElm == null) {
				throw new IllegalArgumentException("The document has no document element.");
			}

			DocumentType inputDocType = document.getDoctype();
			// Obtain a DOM implementation with modern CSS support
			CSSDOMImplementation impl = createCSSDOMImplementation();

			// Obtain the new DocType, if necessary
			DocumentType docType = null;
			String docTypeName;
			if (inputDocType != null && (docTypeName = inputDocType.getName()) != null) {
				docType = impl.createDocumentType(docTypeName, inputDocType.getPublicId(),
						inputDocType.getSystemId());
			}

			// Instantiate a document of the correct type
			if (isHTMLDocument(inputDocElm, inputDocType)) {
				cssDocument = impl.createDocument(null, null, docType);
			} else {
				cssDocument = impl.createDocument("", null, docType);
			}

			// Set the documentURI
			cssDocument.setDocumentURI(document.getDocumentURI());

			// Import and append the document element
			Node docElm = cssDocument.importNode(inputDocElm, true);
			cssDocument.appendChild(docElm);
		}

		transcodeDOMDocument(cssDocument, output, selector);
	}

	/**
	 * Determine whether the document is HTML.
	 * 
	 * @param docElm  the document element to check.
	 * @param docType the document type of the document to check.
	 * @return {@code true} if the document is HTML or XHTML.
	 */
	private boolean isHTMLDocument(Element docElm, DocumentType docType) {
		String tagName = docElm.getTagName();
		return "html".equalsIgnoreCase(tagName) || "html".equalsIgnoreCase(docElm.getLocalName())
				|| (docType != null && "html".equalsIgnoreCase(docType.getName()));
	}

	/**
	 * Transcode a SVG document styled with CSS 3 using the given transcoder.
	 * 
	 * <p>
	 * This method attempts to convert advanced CSS into something that EchoSVG can
	 * understand. It may or may not succeed.
	 * </p>
	 * 
	 * @param document the CSS-enabled input document. If its {@code documentURI}
	 *                 ends with {@code .html}, HTML processing is enabled.
	 * @param output   the {@code TranscoderOutput} to write the result.
	 * @param selector the selector to find the topmost {@code svg} element
	 *                 containing the subtree to be transcoded. If {@code null}, it
	 *                 is assumed that it is the document element (the whole
	 *                 document being a SVG document). If not {@code null}, HTML
	 *                 processing is used.
	 * 
	 * @throws TranscoderException If an error occured while transcoding.
	 * @throws IOException         If any I/O error occurs.
	 */
	private void transcodeDOMDocument(DOMDocument document, TranscoderOutput output,
			String selector) throws TranscoderException, IOException {
		DocumentType docType = null;

		// Determine the SVG root element
		DOMElement svgRoot = null;
		if (selector == null) {
			selector = (String) transcoder.getTranscodingHints()
					.get(SVGAbstractTranscoder.KEY_SVG_SELECTOR);
		}
		if (selector != null && (selector = selector.trim()).length() != 0) {
			svgRoot = document.querySelector(selector);
		}
		if (svgRoot == null) {
			svgRoot = document.getDocumentElement();
			docType = document.getDoctype();
		}

		boolean cssContext = false;
		// The svg root must be a SVG element
		if (!SVGConstants.SVG_SVG_TAG.equals(svgRoot.getLocalName())) {
			cssContext = true;
			docType = null;
			if (selector == null) {
				svgRoot = document.getElementsByTagNameNS("*", "svg").item(0);
				if (svgRoot == null) {
					String msg = "Document contains no <svg> elements.";
					throw new TranscoderException(msg);
				}
				if (!SVGConstants.SVG_NAMESPACE_URI.equals(svgRoot.getNamespaceURI())) {
					throw new TranscoderException(
							"<svg> is not in the svg namespace, please use a different parser.");
				}
			} else {
				// Before throwing the exception, sanitize possibly untrusted
				// selector by removing control characters ('Other, Control'
				// Unicode category).
				selector = selector.replaceAll("\\p{Cc}", "*CTRL*");
				String msg = "Element selected by '" + selector + "' is not a <svg>.";
				throw new TranscoderException(msg);
			}
		}

		boolean isSVG12;
		String version = svgRoot.getAttribute("version");
		if (version.length() == 0) {
			// Assume 1.2 unless doctype Public ID is 1.0
			isSVG12 = docType == null || !"-//W3C//DTD SVG 1.0//EN".equals(docType.getPublicId());
		} else {
			isSVG12 = version.indexOf('2') != -1;
		}

		// Now create the SVG document from the SVG implementation
		org.w3c.dom.DOMImplementation svgImpl;
		if (!isSVG12) {
			svgImpl = SVGDOMImplementation.getDOMImplementation();
		} else {
			svgImpl = SVG12DOMImplementation.getDOMImplementation();
		}

		// Create the DOCTYPE if appropriate, then the SVG document
		DocumentType svgDocType = null;
		if (docType != null) {
			svgDocType = svgImpl.createDocumentType(docType.getName(), docType.getPublicId(),
					docType.getSystemId());
		}
		org.w3c.dom.Document svgDoc = svgImpl.createDocument(SVGConstants.SVG_NAMESPACE_URI, null,
				svgDocType);
		svgDoc.setDocumentURI(document.getDocumentURI());

		// Check for an alternate style sheet
		String alt = (String) transcoder.getTranscodingHints()
				.get(SVGAbstractTranscoder.KEY_ALTERNATE_STYLESHEET);

		// Check for user style sheet
		String userSheetUri = (String) transcoder.getTranscodingHints()
				.get(SVGAbstractTranscoder.KEY_USER_STYLESHEET_URI);

		// Set a DeviceFactory
		MyDeviceFactory devFactory = new MyDeviceFactory();
		document.getImplementation().setDeviceFactory(devFactory);
		devFactory.setHints(svgRoot);

		// Check for a target medium
		String medium = (String) transcoder.getTranscodingHints()
				.get(SVGAbstractTranscoder.KEY_MEDIA);
		if (medium == null || (medium = medium.trim()).length() == 0) {
			// This won't match a real medium but the rest of the machinery will work
			medium = "medium";
		}
		try {
			document.setTargetMedium(medium);
		} catch (CSSMediaException e) {
		}

		// Set the user style sheet, if any
		if (userSheetUri != null) {
			ParsedURL purl = new ParsedURL(userSheetUri);
			try (InputStream is = purl.openStream()) {
				String conType = purl.getContentType();
				String conEnc = purl.getContentEncoding();
				Reader userRe = AgentUtil.inputStreamToReader(is, conType, conEnc,
						StandardCharsets.UTF_8);
				document.getImplementation()
						.setUserStyleSheet(purl.getPostConnectionURL(), userRe);
			}
		}

		// If there is an alternate style sheet, set it
		if (alt != null && (alt = alt.trim()).length() != 0) {
			document.setSelectedStyleSheetSet(alt);
		}

		if (cssContext) {
			// We are in CSS context, need to apply some rules
			// see https://svgwg.org/specs/integration/#svg-css-sizing
			TranscoderSizingHelper.defaultDimensions(svgRoot);
		}

		// Now fill the SVG document with computed styles
		copyWithComputedStyles(svgRoot, svgDoc, svgDoc);

		// Dispose canvas resources, if any
		MyDeviceFactory.MyCanvas canvas = (MyDeviceFactory.MyCanvas) document.getCanvas();
		canvas.dispose();

		// If no error handler is set, use the default
		if (transcoder.getErrorHandler() == null) {
			ErrorHandler handler = new DefaultErrorHandler();
			transcoder.setErrorHandler(handler);
		}

		// Transcode
		TranscoderInput input = new TranscoderInput(svgDoc);
		transcoder.transcode(input, output);

		// Set the final document as alternative output
		if (output.getDocument() == null) {
			output.setDocument(svgDoc);
		}
	}

	private static void copyWithComputedStyles(DOMNode node, Document svgDoc, Node svgParent) {
		Node svgNode;

		if (node.getNodeType() == Node.ELEMENT_NODE) {
			if ("foreignObject".equals(node.getLocalName())) {
				// <foreignObject> element
				DOMElement fo = (DOMElement) node;
				Element flowRoot = svgDoc.createElementNS(SVGConstants.SVG_NAMESPACE_URI,
						"flowRoot");
				svgParent.appendChild(flowRoot);
				flowRoot.setAttributeNS("http://www.w3.org/XML/1998/namespace", "space",
						"preserve");
				replaceForeignSubtree(fo, svgDoc, flowRoot);
				return;
			} else {
				svgNode = importElement((DOMElement) node, svgDoc);
			}
		} else {
			svgNode = svgDoc.importNode(node, false);
		}

		svgParent.appendChild(svgNode);

		// Repeat the process for child nodes, if any
		if (node.hasChildNodes()) {
			for (DOMNode n : node.getChildNodes()) {
				copyWithComputedStyles(n, svgDoc, svgNode);
			}
		}
	}

	/**
	 * Import an element to SVG document.
	 * 
	 * @param elm    the element to import.
	 * @param svgDoc the document to import to.
	 * @return the imported element.
	 */
	private static Element importElement(DOMElement elm, Document svgDoc) {
		Element svgElm;
		String name = elm.getLocalName();
		svgElm = (Element) svgDoc.importNode(elm, false);
		// If it's a no-style element, it is imported but excluded from style
		// computations or replacement
		if (!noStyle.contains(name)) {
			fillStyleAttribute(elm, svgElm);
		}
		return svgElm;
	}

	private static void fillStyleAttribute(DOMElement elm, Element svgElm) {
		// Compute the style
		ComputedCSSStyle style = elm.getComputedStyle(null);

		// If we got any property, set the 'style' attribute
		if (!style.isEmpty()) {
			// Use getMinifiedCssText() instead of getCssText
			// because EchoSVG does not support some longhands decomposed
			// from shorthands like 'mask' or 'text-decoration'.
			svgElm.setAttribute(SVGConstants.SVG_STYLE_ATTRIBUTE, style.getMinifiedCssText());
		}
	}

	private static void replaceForeignSubtree(DOMElement fo, Document svgDoc, Element flowRoot) {
		if (fo.getChildElementCount() > 1) {
			// Won't handle this
			return;
		}

		// Make sure that we use SVG 1.2
		SVGOMSVGElement svgSvgElm = (SVGOMSVGElement) svgDoc.getDocumentElement();
		svgSvgElm.setAttribute("version", "1.2");

		// Obtain width and height if possible
		String xattr = fo.getAttributeNS(null, SVGConstants.SVG_X_ATTRIBUTE);
		String yattr = fo.getAttributeNS(null, SVGConstants.SVG_Y_ATTRIBUTE);
		String hattr = fo.getAttributeNS(null, SVGConstants.SVG_HEIGHT_ATTRIBUTE);
		String wattr = fo.getAttributeNS(null, SVGConstants.SVG_WIDTH_ATTRIBUTE);
		float width = numericWidth(fo, wattr);

		// Create flowDiv element
		Element flowDiv = svgDoc.createElementNS(SVGConstants.SVG_NAMESPACE_URI, "flowDiv");
		// Create region element
		Element flowRegion = svgDoc.createElementNS(SVGConstants.SVG_NAMESPACE_URI, "flowRegion");

		flowRoot.appendChild(flowRegion);
		flowRoot.appendChild(flowDiv);

		// Compute the style
		ComputedCSSStyle style = fo.getComputedStyle(null);
		if (!style.isEmpty()) {
			// Set to flowDiv in case there are inheritable properties
			flowDiv.setAttribute(SVGConstants.SVG_STYLE_ATTRIBUTE, style.getMinifiedCssText());
		}

		DOMElement elm = fo.getFirstElementChild();
		if (SVGConstants.SVG_NAMESPACE_URI.equals(elm.getNamespaceURI())) {
			if (SVGConstants.SVG_SVG_TAG.equals(elm.getLocalName())) {
				// Do not replace this one
				Element svgElm = importElement(elm, svgDoc);
				flowRoot.appendChild(svgElm);
			}
		} else {
			// Compute the style
			style = elm.getComputedStyle(null);
			// If a block element, compute box model
			String display = style.getDisplay();
			boolean isBlock = "block".equals(display) || "inline-block".equals(display);
			if (isBlock) {
				Element rect = svgDoc.createElementNS(SVGConstants.SVG_NAMESPACE_URI, "rect");
				copyAttributes(fo, rect);
				rect.setAttribute("visibility", "hidden");

				if (!xattr.isEmpty()) {
					rect.setAttribute(SVGConstants.SVG_X_ATTRIBUTE, xattr);
				}
				if (!yattr.isEmpty()) {
					rect.setAttribute(SVGConstants.SVG_Y_ATTRIBUTE, yattr);
				}

				BoxValues box = style.getBoxValues(CSSUnit.CSS_PX);
				float blockWidth = box.getWidth();
				if (blockWidth > 1e-4f) {
					width = blockWidth;
					box.fillBoxValues(style);
				} else if (!wattr.isEmpty()) {
					if ("0".equals(wattr)) {
						return;
					}
					rect.setAttribute(SVGConstants.SVG_WIDTH_ATTRIBUTE, wattr);
				}
				rect.setAttribute("style", style.getMinifiedCssText());

				flowRegion.appendChild(rect);

				float height = replaceElement(elm, svgDoc, flowDiv, width);
				String heightStr = "";
				StyleValue cssVal = style.getCSSValue(SVGConstants.SVG_HEIGHT_ATTRIBUTE);
				String s;
				if (cssVal == null
						|| CSSConstants.CSS_AUTO_VALUE.equalsIgnoreCase(s = cssVal.getCssText())) {
					if (!hattr.isEmpty()) {
						if (!CSSConstants.CSS_AUTO_VALUE.equalsIgnoreCase(hattr)) {
							heightStr = hattr;
						}
					} else if (height > 1e-4f) {
						heightStr = Float.toString(height + 0.1f);
					}
				} else {
					heightStr = s;
				}
				if (!heightStr.isEmpty()) {
					rect.setAttribute(SVGConstants.SVG_HEIGHT_ATTRIBUTE, heightStr);
				}
			} // Ignore non-blocks
		}
	}

	private static float numericWidth(DOMElement origElt, String attrValue) {
		float length;
		if (!attrValue.isEmpty()) {
			try {
				length = Float.parseFloat(attrValue);
			} catch (NumberFormatException e) {
				length = svgRootWidth(origElt);
			}
		} else {
			length = svgRootWidth(origElt);
		}
		return length;
	}

	private static void copyAttributes(DOMElement fo, Element rect) {
		for (Attr attr : fo.getAttributes()) {
			rect.setAttributeNS(attr.getNamespaceURI(), attr.getName(), attr.getValue());
		}
	}

	private static float replaceElement(DOMElement elm, Document svgDoc, Element svgParent,
			float regionWidth) {
		float deltaHeight = 0f;
		ComputedCSSStyle style = elm.getComputedStyle(null);
		float lineHeight = style.getComputedLineHeight(1.1f) / 0.75f; // line-height in px
		float fontSize = style.getComputedFontSize() / 0.75f; // font-size in px
		float exSize;
		DOMDocument origDocument = elm.getOwnerDocument();
		StyleDatabase sdb = origDocument.getStyleDatabase();
		if (sdb != null) {
			String fontFamily = style.getUsedFontFamily();
			exSize = sdb.getExSizeInPt(fontFamily, fontSize) / 0.75f;
		} else {
			exSize = fontSize / 2f;
		}

		String display = style.getDisplay();
		boolean isBlock = "block".equals(display) || "inline-block".equals(display);
		String elemName;
		if (isBlock) {
			elemName = "flowPara";
		} else if ("br".equalsIgnoreCase(elm.getLocalName())) {
			elemName = "flowLine";
			deltaHeight = fontSize;
		} else {
			elemName = "flowSpan";
		}

		int whiteSpace = convertWhitespace(elm, style);

		Element flowElm;

		if (elm.getFirstElementChild() == null) {
			// No child elements
			flowElm = svgDoc.createElementNS(SVGConstants.SVG_NAMESPACE_URI, elemName);
			if (!style.isEmpty()) {
				flowElm.setAttribute("style", style.getMinifiedCssText());
			}

			if (elm.hasChildNodes()) {
				String content = elm.getTextContent();
				switch (whiteSpace) {
				case WHITE_SPACE_NORMAL:
					content = content.trim();
					break;
				case WHITE_SPACE_PRE_LINE:
					content = content.replace(" ", "").replace("\t", "");
					break;
				default:
				}
				if (content.isEmpty()) {
					return deltaHeight;
				}
				Text text = svgDoc.createTextNode(content);
				flowElm.appendChild(text);
				deltaHeight += computeHeight(content, regionWidth, lineHeight, exSize);
			}
		} else {
			// Does it have text content?
			if (!hasTextContent(elm, whiteSpace)) {
				flowElm = svgDoc.createElementNS(SVGConstants.SVG_NAMESPACE_URI,
						SVG12Constants.SVG_FLOW_PARA_TAG);
				if (!style.isEmpty()) {
					flowElm.setAttribute("style", style.getMinifiedCssText());
				}
				Iterator<DOMElement> elmIt = elm.elementIterator();
				while (elmIt.hasNext()) {
					deltaHeight += replaceElement(elmIt.next(), svgDoc, flowElm, regionWidth);
				}
			} else {
				flowElm = svgDoc.createElementNS(SVGConstants.SVG_NAMESPACE_URI, elemName);
				if (!style.isEmpty()) {
					flowElm.setAttribute("style", style.getMinifiedCssText());
				}

				StringBuilder buf = new StringBuilder();
				Iterator<DOMNode> it = elm.iterator();
				while (it.hasNext()) {
					DOMNode node = it.next();
					switch (node.getNodeType()) {
					case Node.ELEMENT_NODE:
						if (buf.length() > 0) {
							String s = buf.toString();
							Text text = svgDoc.createTextNode(s);
							flowElm.appendChild(text);
							buf.setLength(0);
							deltaHeight += computeHeight(s, regionWidth, lineHeight, exSize);
						}
						deltaHeight += replaceElement((DOMElement) node, svgDoc, flowElm, regionWidth);
						break;
					case Node.TEXT_NODE:
					case Node.CDATA_SECTION_NODE:
						String s = node.getNodeValue();
						if (s != null) {
							switch (whiteSpace) {
							case WHITE_SPACE_NORMAL:
								s = s.trim().replace('\t', ' ');
								break;
							case WHITE_SPACE_PRE_LINE:
								s = s.replace('\t', ' ').replace("  ", " ");
								break;
							default:
							}
							if (!s.isEmpty()) {
								if (buf.length() > 0) {
									buf.append(' ');
								}
								buf.append(s);
							}
						}
						break;
					}
				}
				if (buf.length() > 0) {
					String s = buf.toString();
					Text text = svgDoc.createTextNode(s);
					flowElm.appendChild(text);
					deltaHeight += computeHeight(s, regionWidth, lineHeight, exSize);
				}
			}
		}
		svgParent.appendChild(flowElm);

		return deltaHeight;
	}

	/**
	 * Sequences of white space are collapsed. Newline characters in the source are
	 * handled the same as other white spaces. Lines are broken as necessary to fill
	 * line boxes.
	 */
	private static final int WHITE_SPACE_NORMAL = 1;

	/**
	 * Sequences of white space are preserved. Lines are only broken at newline
	 * characters in the source and at &lt;br&gt; elements.
	 */
	private static final int WHITE_SPACE_PRE = 2;

	/**
	 * Sequences of white space are preserved. Lines are broken at newline
	 * characters, at &lt;br&gt;, and as necessary to fill line boxes.
	 */
	private static final int WHITE_SPACE_PRE_WRAP = 3;

	/**
	 * Sequences of white space are collapsed. Lines are broken at newline
	 * characters, at &lt;br&gt;, and as necessary to fill line boxes.
	 */
	private static final int WHITE_SPACE_PRE_LINE = 4;

	private static int convertWhitespace(DOMElement elm, ComputedCSSStyle style) {
		int wsi;
		String wsp = style.getWhiteSpace();
		wsp = wsp.toLowerCase(Locale.ROOT);
		switch (wsp) {
		case "pre":
		case "preserve nowrap":
		case "nowrap preserve":
			wsi = WHITE_SPACE_PRE;
			break;
		case "pre-wrap":
		case "preserve wrap":
		case "wrap preserve":
			wsi = WHITE_SPACE_PRE_WRAP;
			break;
		case "pre-line":
		case "preserve-breaks wrap":
		case "wrap preserve-breaks":
			wsi = WHITE_SPACE_PRE_LINE;
			break;
		default:
			String preserve = elm.getAttributeNS("http://www.w3.org/XML/1998/namespace", "space");
			if ("preserve".equalsIgnoreCase(preserve)) {
				wsi = WHITE_SPACE_PRE;
			} else {
				wsi = WHITE_SPACE_NORMAL;
			}
		}
		return wsi;
	}

	private static boolean hasTextContent(DOMElement elm, int whiteSpace) {
		Iterator<DOMNode> it = elm.iterator();
		while (it.hasNext()) {
			DOMNode node = it.next();
			switch (node.getNodeType()) {
			case Node.TEXT_NODE:
			case Node.CDATA_SECTION_NODE:
				String s = node.getNodeValue();
				if (s != null && !s.isEmpty()) {
					switch (whiteSpace) {
					case WHITE_SPACE_NORMAL:
						s = s.trim();
						break;
					case WHITE_SPACE_PRE_LINE:
						s = s.replace(" ", "").replace("\t", "");
						break;
					default:
					}
					if (!s.isEmpty()) {
						return true;
					}
				}
			default:
			}
		}
		return false;
	}

	private static float computeHeight(String text, float width, float lineHeight, float exSize) {
		int chWidth = (int) Math.floor(width / exSize);
		// chWidth is the width of the box, expressed in chars.
		if (chWidth == 0) {
			return Float.NaN;
		}
		int lineCount = 1;
		int tLen = text.length();
		if (chWidth <= tLen) {
			int lbound = 0;
			int i = 0;
			int from;
			do {
				from = i + chWidth;
				if (from >= tLen) {
					break;
				}
				i = lastNonLetterOrDigitIndex(text, from, lbound);
				if (i == lbound) {
					// Overflows
					i = nonLetterOrDigitIndex(text, from, chWidth);
				}
				i++;
				lbound = i;
				lineCount++;
			} while (i < tLen);
		}

		return lineHeight * lineCount;
	}

	static int nonLetterOrDigitIndex(CharSequence seq, int fromIndex, int upperBound) {
		int i = fromIndex;
		while (i < upperBound && Character.isLetterOrDigit(seq.charAt(i))) {
			i++;
		}
		return i;
	}

	static int lastNonLetterOrDigitIndex(CharSequence seq, int fromIndex, int lowerBound) {
		int i = fromIndex;
		while (i > lowerBound && Character.isLetterOrDigit(seq.charAt(i))) {
			i--;
		}
		return i;
	}

	private static float svgRootWidth(DOMElement fo) {
		DOMNode n = fo;
		do {
			n = n.getParentNode();
		} while (n != null && !SVGConstants.SVG_SVG_TAG.equalsIgnoreCase(n.getLocalName()));

		DOMElement svgRoot = (DOMElement) n;
		if (svgRoot != null) {
			ComputedCSSStyle rootStyle = svgRoot.getComputedStyle(null);
			StyleValue cssVal = rootStyle.getCSSValue(SVGConstants.SVG_WIDTH_ATTRIBUTE);
			if (cssVal != null && cssVal.getPrimitiveType() == Type.NUMERIC) {
				CSSTypedValue vWidth = (CSSTypedValue) cssVal;
				if (CSSUnit.isLengthUnitType(vWidth.getUnitType())) {
					return vWidth.getFloatValue();
				}
			}
		}

		float w;
		StyleDatabase sdb = fo.getOwnerDocument().getStyleDatabase();
		if (sdb != null) {
			w = sdb.getDeviceWidth();
		} else {
			w = 400f;
		}
		return w;
	}

	// Device Factory

	private class MyDeviceFactory implements DeviceFactory {

		private final MyStyleDatabase sdb = new MyStyleDatabase();

		private float height = 0f, width = 0f;

		@Override
		public StyleDatabase getStyleDatabase(String medium) {
			return sdb;
		}

		/**
		 * Set some style database information using the transcoding hints and the SVG
		 * root element.
		 * 
		 * @param svgRoot the SVG root element.
		 */
		void setHints(DOMElement svgRoot) {
			TranscodingHints transcodingHints = getTranscoder().getTranscodingHints();
			// Width
			Float width = (Float) transcodingHints.get(SVGAbstractTranscoder.KEY_WIDTH);
			if (width != null) {
				this.width = width.floatValue();
			} else {
				try {
					ComputedCSSStyle style = svgRoot.getComputedStyle(null);
					StyleValue val = style.getCSSValue(SVGConstants.SVG_WIDTH_ATTRIBUTE);
					if (val != null && val.getPrimitiveType() == Type.NUMERIC) {
						this.width = ((CSSTypedValue) val).getFloatValue();
					}
				} catch (RuntimeException e) {
				}
				if (this.width == 0f) {
					width = (Float) transcodingHints.get(SVGAbstractTranscoder.KEY_DEFAULT_WIDTH);
					if (width != null) {
						this.width = width.floatValue();
					} else {
						this.width = 400f;
					}
				}
			}
			// Height
			Float height = (Float) transcodingHints.get(SVGAbstractTranscoder.KEY_HEIGHT);
			if (height != null) {
				this.height = height.floatValue();
			} else {
				try {
					ComputedCSSStyle style = svgRoot.getComputedStyle(null);
					StyleValue val = style.getCSSValue(SVGConstants.SVG_HEIGHT_ATTRIBUTE);
					if (val != null && val.getPrimitiveType() == Type.NUMERIC) {
						this.height = ((CSSTypedValue) val).getFloatValue();
					}
				} catch (RuntimeException e) {
				}
				if (this.height == 0) {
					height = (Float) transcodingHints.get(SVGAbstractTranscoder.KEY_DEFAULT_HEIGHT);
					if (height != null) {
						this.height = height.floatValue();
					} else {
						this.height = 400f;
					}
				}
			}
		}

		@Override
		public CSSCanvas createCanvas(String medium, CSSDocument doc) {
			CSSCanvas canvas;
			if (transcoder instanceof ImageTranscoder) {
				BufferedImage dest = ((ImageTranscoder) transcoder).createImage(Math.round(width),
						Math.round(height));
				Graphics2D graphics2d = dest.createGraphics();
				canvas = new Graphics2DCanvas(doc, graphics2d);
			} else {
				canvas = new MyCanvas(doc);
			}
			return canvas;
		}

		private class MyStyleDatabase extends AbstractStyleDatabase {

			private static final long serialVersionUID = 1L;

			private final List<String> fonts = getAvailableFontList();

			private List<String> getAvailableFontList() {
				return Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment()
						.getAvailableFontFamilyNames());
			}

			@Override
			public String getDefaultGenericFontFamily(String genericFamily) {
				return genericFamily;
			}

			@Override
			public boolean isFontFaceName(String requestedFamily) {
				return false;
			}

			@Override
			public int getColorDepth() {
				// We do not have the actual Graphics2D here yet, but we try
				GraphicsEnvironment genv = GraphicsEnvironment.getLocalGraphicsEnvironment();
				java.awt.GraphicsConfiguration gConfiguration = genv.getDefaultScreenDevice()
						.getDefaultConfiguration();
				int bpc = 255;
				if (gConfiguration != null) {
					int[] comp = gConfiguration.getColorModel().getComponentSize();
					for (int i = 0; i < 3; i++) {
						if (bpc > comp[i]) {
							bpc = comp[i];
						}
					}
				}
				return bpc;
			}

			@Override
			public float getDeviceHeight() {
				return height;
			}

			@Override
			public float getDeviceWidth() {
				return width;
			}

			@Override
			protected boolean isFontFamilyAvailable(String fontFamily) {
				return fonts.contains(fontFamily);
			}

			@Override
			public CSSTypedValue getInitialColor() {
				boolean darkMode = "dark".equalsIgnoreCase(
						(String) transcoder.getTranscodingHints().get(SVGAbstractTranscoder.KEY_PREFERS_COLOR_SCHEME));
				return darkMode ? darkmodeInitialColor : super.getInitialColor();
			}

			@Override
			public boolean supports(String property, LexicalUnit lunit) {
				ValueFactory valueFactory = new ValueFactory();
				CSSValue value = valueFactory.createCSSValue(lunit);
				if ("color".equalsIgnoreCase(property)
						|| "background-color".equalsIgnoreCase(property)) {
					return supportsColor(value);
				}
				return value.getCssValueType() == CssType.TYPED
						&& isSupportedType((CSSTypedValue) value);
			}

			private boolean supportsColor(CSSValue value) {
				switch (value.getPrimitiveType()) {
				case COLOR:
				case COLOR_MIX:
					return true;
				case IDENT:
					return ColorIdentifiers.getInstance()
							.isColorIdentifier(value.getCssText().toLowerCase(Locale.ROOT));
				default:
					return false;
				}
			}

			private boolean isSupportedType(CSSTypedValue value) {
				short unit = value.getUnitType();
				/*
				 * Supported units are: absolute lengths, em, ex, angles and times
				 */
				return (unit >= CSSUnit.CSS_PX && unit <= CSSUnit.CSS_EX)
						|| CSSUnit.isAngleUnitType(unit) || CSSUnit.isTimeUnitType(unit);
			}

			@Override
			public boolean supports(SelectorList selectors) {
				for (Selector selector : selectors) {
					if (!supports(selector)) {
						return false;
					}
				}
				return true;
			}

			private boolean supports(Selector selector) {
				if (selector != null) {
					switch (selector.getSelectorType()) {
					case CHILD:
					case DESCENDANT:
					case DIRECT_ADJACENT:
					case SUBSEQUENT_SIBLING:
						CombinatorSelector combSel = (CombinatorSelector) selector;
						return supports(combSel.getSelector())
								&& supports(combSel.getSecondSelector());
					case CONDITIONAL:
						ConditionalSelector condSel = (ConditionalSelector) selector;
						return supports(condSel.getSimpleSelector())
								&& supports(condSel.getCondition());
					case COLUMN_COMBINATOR:
						return false;
					default:
					}
				}
				return true;
			}

			private boolean supports(Condition condition) {
				switch (condition.getConditionType()) {
				case AND:
					CombinatorCondition combCond = (CombinatorCondition) condition;
					return supports(combCond.getFirstCondition())
							&& supports(combCond.getSecondCondition());
				case SELECTOR_ARGUMENT:
					ArgumentCondition argCond = (ArgumentCondition) condition;
					SelectorList selist = argCond.getSelectors();
					return selist == null || supports(selist);
				case PSEUDO_CLASS:
				case PSEUDO_ELEMENT:
					break;
				default:
					return true;
				}
				return false;
			}

		}

		private class MyCanvas extends AbstractCSSCanvas {

			private CSSDocument document;

			protected MyCanvas(CSSDocument doc) {
				super();
				document = doc;
			}

			@Override
			public CSSDocument getDocument() {
				return document;
			}

			@Override
			public StyleDatabase getStyleDatabase() {
				return sdb;
			}

			@Override
			protected String getOverflowBlock() {
				return "none";
			}

			@Override
			protected String getOverflowInline() {
				return "none";
			}

			@Override
			protected String getPointerAccuracy() {
				return "none";
			}

			/**
			 * The desire for light or dark color schemes.
			 * 
			 * @return the {@code prefers-color-scheme} feature
			 */
			@Override
			protected String getPrefersColorScheme() {
				final String defPcs = "light";
				String pcs;
				try {
					pcs = (String) transcoder.getTranscodingHints()
							.getOrDefault(SVGAbstractTranscoder.KEY_PREFERS_COLOR_SCHEME, defPcs);
				} catch (ClassCastException e) {
					pcs = defPcs;
				}
				return pcs;
			}

			@Override
			protected float getResolution() {
				return Float.POSITIVE_INFINITY;
			}

			void dispose() {
			}

		}

		private class Graphics2DCanvas extends MyCanvas {

			final Graphics2D graphics2d;

			protected Graphics2DCanvas(CSSDocument doc, Graphics2D graphics2d) {
				super(doc);
				this.graphics2d = graphics2d;
			}

			@Override
			public int stringWidth(String text, CSSComputedProperties style) {
				java.awt.Font font = AWTHelper.createFont(style);
				FontMetrics fm = graphics2d.getFontMetrics(font);
				return fm.stringWidth(text);
			}

			@Override
			void dispose() {
				graphics2d.dispose();
			}

		}

	}

}
