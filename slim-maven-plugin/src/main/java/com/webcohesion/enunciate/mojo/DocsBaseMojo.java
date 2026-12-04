/**
 * Copyright © 2006-2016 Web Cohesion (info@webcohesion.com)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.webcohesion.enunciate.mojo;

import com.webcohesion.enunciate.Enunciate;
import com.webcohesion.enunciate.module.DocumentationProviderModule;
import com.webcohesion.enunciate.module.EnunciateModule;

import org.apache.maven.doxia.sink.Sink;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.LifecyclePhase;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;
import org.apache.maven.plugins.annotations.ResolutionScope;
import org.apache.maven.reporting.MavenReport;
import org.apache.maven.reporting.MavenReportException;

import java.io.File;
import java.io.IOException;
import java.util.Locale;

/**
 * Generates the Enunciate documentation, including any client-side libraries.
 *
 * @author Ryan Heaton
 */
@Mojo ( name = "docs", defaultPhase = LifecyclePhase.PROCESS_SOURCES, requiresDependencyResolution = ResolutionScope.COMPILE_PLUS_RUNTIME, threadSafe = true )
public class DocsBaseMojo extends ConfigMojo implements MavenReport {

  /**
   * The directory where the docs are put.
   */
  @Parameter( defaultValue = "${project.reporting.outputDirectory}", property = "enunciate.docsDir", required = true )
  protected String docsDir;

  /**
   * The name of the subdirectory where the documentation is put.
   */
  @Parameter
  protected String docsSubdir = "apidocs";

  /**
   * The temporary staging directory for Enunciate-generated documentation. This is only required for "site" inclusion.
   */
  @Parameter( defaultValue = "${project.build.directory}/enunciate-docs-staging", required = true )
  protected String docsStagingDir;

  /**
   * The name of the index page.
   */
  @Parameter
  protected String indexPageName;

  /**
   * The name of the docs report.
   */
  @Parameter( defaultValue = "Web Service API")
  protected String reportName;

  /**
   * The description of the docs report.
   */
  @Parameter( defaultValue = "Web Service API Documentation" )
  protected String reportDescription;

  private Exception siteError = null;

  @Override
  protected void applyAdditionalConfiguration(EnunciateModule module) {
    super.applyAdditionalConfiguration(module);

    if (module instanceof DocumentationProviderModule) {
      DocumentationProviderModule docsProvider = (DocumentationProviderModule) module;
      docsProvider.setDefaultDocsDir(new File(this.docsStagingDir));
      if (this.docsSubdir != null) {
        docsProvider.setDefaultDocsSubdir(this.docsSubdir);
      }
    }
  }

  @Override
  public void execute() throws MojoExecutionException, MojoFailureException {
    //if this method is called, it means we're _not_ being invoked via the maven site plugin. Therefore, we don't need a staging area:
    this.docsStagingDir = docsDir;

    super.execute();
  }

  @Override
  public void generate(org.apache.maven.doxia.sink.Sink sink, java.util.Locale locale) throws MavenReportException {
    generate();
  }

  private void generate() throws MavenReportException {
    if (this.siteError != null) {
      throw new MavenReportException("Unable to generate Enunciate documentation.", this.siteError);
    }

    //first get rid of the empty page the site plugin puts there, in order to make room for the documentation.
    new File(getReportOutputDirectory(), this.indexPageName == null ? "index.html" : this.indexPageName).delete();

    Enunciate enunciate = (Enunciate) getPluginContext().get(ConfigMojo.ENUNCIATE_PROPERTY);
    try {
      enunciate.copyDir(getReportStagingDirectory(), getReportOutputDirectory());
    }
    catch (IOException e) {
      throw new MavenReportException("Unable to copy Enunciate documentation from the staging area to the report directory.", e);
    }
  }

  public String getOutputName() {
    String indexName = "index";
    if (this.indexPageName != null) {
      if (this.indexPageName.indexOf('.') > 0) {
        indexName = this.indexPageName.substring(0, this.indexPageName.indexOf('.'));
      }
      else {
        indexName = this.indexPageName;
      }
    }
    return this.docsSubdir == null ? indexName : (this.docsSubdir + "/" + indexName);
  }

  public String getName(Locale locale) {
    return this.reportName;
  }

  public String getCategoryName() {
    return CATEGORY_PROJECT_REPORTS;
  }

  public String getDescription(Locale locale) {
    return this.reportDescription;
  }

  public void setReportOutputDirectory(File outputDirectory) {
    this.docsDir = outputDirectory.getAbsolutePath();
  }

  public File getReportOutputDirectory() {
    File outputDir = new File(this.docsDir);
    if (this.docsSubdir != null) {
      outputDir = new File(outputDir, this.docsSubdir);
    }
    return outputDir;
  }

  public File getReportStagingDirectory() {
    File outputDir = new File(this.docsStagingDir);
    if (this.docsSubdir != null) {
      outputDir = new File(outputDir, this.docsSubdir);
    }
    return outputDir;
  }

  public boolean isExternalReport() {
    return true;
  }

  /**
   * Whether the MavenReport API we're running against (the site plugin's copy, which shadows ours) is the Doxia 2 one,
   * i.e. declares generate(org.apache.maven.doxia.sink.Sink, Locale). Doxia 1 (maven-reporting-api 3.x, used by
   * maven-site-plugin before 3.20.0) declares only generate(org.codehaus.doxia.sink.Sink, Locale).
   *
   * @return Whether the reporting API is the Doxia 2 one.
   */
  static boolean isDoxia2ReportingApi() {
    try {
      MavenReport.class.getMethod("generate", Sink.class, Locale.class);
      return true;
    }
    catch (NoSuchMethodException e) {
      return false;
    }
  }

  public boolean canGenerateReport() {
    if (this.skipEnunciate) {
      return false;
    }

    if (!isDoxia2ReportingApi()) {
      // The site plugin would call the Doxia 1 generate(org.codehaus.doxia.sink.Sink, Locale), which this report no
      // longer implements. It catches the resulting AbstractMethodError and skips the report with only a warning,
      // so say plainly why the docs are missing instead.
      getLog().error("[ENUNCIATE] The Enunciate docs report requires maven-site-plugin 3.21.0 or later (Doxia 2), "
        + "but this site plugin uses the older Doxia 1 reporting API. The \"" + this.reportName + "\" report will "
        + "NOT be generated. Pin maven-site-plugin to 3.21.0+ in <pluginManagement>, or build with Maven 3.10+ "
        + "(which defaults to a Doxia 2 site plugin).");
      return false;
    }

    // for some reason, when running in the "site" lifecycle, the context classloader
    // doesn't get set up the same way it does when doing the default lifecycle
    // so we have to set it up manually here.
    ClassLoader old = Thread.currentThread().getContextClassLoader();
    try {
      Thread.currentThread().setContextClassLoader(getClass().getClassLoader());
      super.execute();
    }
    catch (Exception e) {
      this.siteError = e;
      return false;
    }
    finally {
      Thread.currentThread().setContextClassLoader(old);
    }

    return new File(getReportStagingDirectory(), this.indexPageName == null ? "index.html" : this.indexPageName).exists();
  }
}
