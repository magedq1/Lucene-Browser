package org.example

import org.apache.lucene.queryparser.classic.MultiFieldQueryParser
import org.apache.lucene.analysis.standard.StandardAnalyzer
import org.apache.lucene.index.DirectoryReader
import org.apache.lucene.queryparser.classic.QueryParser
import org.apache.lucene.search.IndexSearcher
import org.apache.lucene.store.FSDirectory
import java.awt.BorderLayout
import java.awt.Dimension
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.io.File
import javax.swing.*
import javax.swing.table.DefaultTableModel
import kotlin.math.min

class LuceneBrowser : JFrame("Kotlin Lucene Browser - Enhanced") {
    private val indexPathField = JTextField()
    private val queryField = JTextField()
    private val searchButton = JButton("Search")
    private val browseButton = JButton("Browse...")
    private val openIndexButton = JButton("Open Index")
    private val indexInfoButton = JButton("Index Info")
    private val showAllButton = JButton("Show All")
    private val nextButton = JButton("Next 50")
    private val prevButton = JButton("Prev 50")
    private val infoLabel = JLabel("No index loaded.")
    private val tableModel = DefaultTableModel()
    private val resultsTable = JTable(tableModel)

    private var directoryReader: DirectoryReader? = null
    private var indexSearcher: IndexSearcher? = null
    private val analyzer = StandardAnalyzer()
    private val knownFields = mutableListOf<String>()
    
    // Pagination state
    private var currentStartDoc = 0
    private val pageSize = 50
    private var isBrowsing = false

    init {
        defaultCloseOperation = EXIT_ON_CLOSE
        size = Dimension(1200, 800) // Larger default size
        layout = BorderLayout()

        createUI()
        setupTable()
    }

    private fun setupTable() {
        tableModel.setColumnIdentifiers(arrayOf("Doc ID", "Score", "Content Preview"))
    }

    private fun createUI() {
        // Top Panel: Index Selection
        val topPanel = JPanel()
        topPanel.layout = BoxLayout(topPanel, BoxLayout.X_AXIS)
        topPanel.border = BorderFactory.createTitledBorder("Index Location")
        
        indexPathField.maximumSize = Dimension(Int.MAX_VALUE, 30)
        
        topPanel.add(Box.createHorizontalStrut(5))
        topPanel.add(indexPathField)
        topPanel.add(Box.createHorizontalStrut(5))
        topPanel.add(browseButton)
        topPanel.add(Box.createHorizontalStrut(5))
        topPanel.add(openIndexButton)
        topPanel.add(Box.createHorizontalStrut(5))
        topPanel.add(indexInfoButton)
        topPanel.add(Box.createHorizontalStrut(5))

        // Search Panel
        val searchPanel = JPanel()
        searchPanel.layout = BoxLayout(searchPanel, BoxLayout.X_AXIS)
        searchPanel.border = BorderFactory.createTitledBorder("Search & Browse")

        queryField.maximumSize = Dimension(Int.MAX_VALUE, 30)
        queryField.addActionListener { search() }

        searchPanel.add(Box.createHorizontalStrut(5))
        searchPanel.add(queryField)
        searchPanel.add(Box.createHorizontalStrut(5))
        searchPanel.add(searchButton)
        searchPanel.add(Box.createHorizontalStrut(5))
        searchPanel.add(showAllButton)
        searchPanel.add(Box.createHorizontalStrut(5))

        // Status Panel (with Pagination)
        val statusPanel = JPanel(BorderLayout())
        statusPanel.border = BorderFactory.createEmptyBorder(5, 5, 5, 5)
        
        val paginationPanel = JPanel()
        paginationPanel.layout = BoxLayout(paginationPanel, BoxLayout.X_AXIS)
        paginationPanel.add(prevButton)
        paginationPanel.add(Box.createHorizontalStrut(10))
        paginationPanel.add(nextButton)
        
        prevButton.isEnabled = false
        nextButton.isEnabled = false
        
        statusPanel.add(infoLabel, BorderLayout.CENTER)
        statusPanel.add(paginationPanel, BorderLayout.EAST)

        // North Container
        val northContainer = JPanel()
        northContainer.layout = BoxLayout(northContainer, BoxLayout.Y_AXIS)
        northContainer.add(topPanel)
        northContainer.add(searchPanel)
        northContainer.add(statusPanel)

        add(northContainer, BorderLayout.NORTH)

        // Center Panel: Results
        resultsTable.fillsViewportHeight = true
        resultsTable.autoResizeMode = JTable.AUTO_RESIZE_OFF // Allow horizontal scroll
        
        val scrollPane = JScrollPane(resultsTable)
        add(scrollPane, BorderLayout.CENTER)

        // Actions
        browseButton.addActionListener {
            val chooser = JFileChooser()
            chooser.fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
            if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                indexPathField.text = chooser.selectedFile.absolutePath
                openIndex()
            }
        }

        openIndexButton.addActionListener { openIndex() }
        indexInfoButton.addActionListener { showIndexInfo() }
        searchButton.addActionListener { search() }
        showAllButton.addActionListener { startBrowse() }
        
        nextButton.addActionListener { 
            if (isBrowsing) {
                currentStartDoc += pageSize
                showPage()
            }
        }
        
        prevButton.addActionListener {
             if (isBrowsing) {
                 currentStartDoc -= pageSize
                 if (currentStartDoc < 0) currentStartDoc = 0
                 showPage()
             }
        }

        resultsTable.addMouseListener(object : MouseAdapter() {
            override fun mouseClicked(e: MouseEvent) {
                if (e.clickCount == 2) {
                    val row = resultsTable.selectedRow
                    if (row != -1) {
                        // Doc ID is always first column
                        val docIdStr = tableModel.getValueAt(row, 0).toString()
                         val docId = docIdStr.toIntOrNull()
                        if (docId != null) {
                            showDocDetails(docId)
                        }
                    }
                }
            }
        })
    }
    
    private fun startBrowse() {
        if (directoryReader == null) {
             JOptionPane.showMessageDialog(this, "Please open an index first.")
             return
        }
        isBrowsing = true
        currentStartDoc = 0
        showPage()
    }
    
    private fun showPage() {
        if (directoryReader == null) return
        
        val maxDoc = directoryReader!!.maxDoc()
        if (currentStartDoc >= maxDoc) {
            currentStartDoc = maxDoc - pageSize
            if (currentStartDoc < 0) currentStartDoc = 0
        }
        
        tableModel.rowCount = 0
        val liveDocs = org.apache.lucene.index.MultiBits.getLiveDocs(directoryReader)
        
        var count = 0
        var i = currentStartDoc
        
        while (count < pageSize && i < maxDoc) {
            // Check if document is deleted
             if (liveDocs != null && !liveDocs.get(i)) {
                 i++
                 continue
             }
             
             try {
                 val doc = directoryReader!!.document(i)
                 val rowData = java.util.Vector<Any>()
                 rowData.add(i) // Doc ID
                 rowData.add("N/A") // Score
                 
                 if (knownFields.isEmpty()) {
                      var preview = ""
                      for (field in doc.fields) {
                          val value = field.stringValue()
                          if (value != null && value.isNotBlank()) {
                              preview = "${field.name()}: $value"
                              break
                          }
                      }
                      if (preview.length > 200) preview = preview.substring(0, 200) + "..."
                      rowData.add(preview)
                 } else {
                      for (fieldName in knownFields) {
                          val values = doc.getValues(fieldName)
                          if (values.isNotEmpty()) {
                               var valStr = values.joinToString(", ")
                               if (valStr.length > 200) valStr = valStr.substring(0, 200) + "..."
                               rowData.add(valStr)
                          } else {
                               rowData.add("")
                          }
                      }
                 }
                 tableModel.addRow(rowData)
                 count++
             } catch (e: Exception) {
                 e.printStackTrace()
             }
             i++
        }
        
        infoLabel.text = "Browsing Docs: $currentStartDoc to ${i - 1} (Total: ${directoryReader!!.numDocs()})"
        
        // Update Buttons
        prevButton.isEnabled = currentStartDoc > 0
        nextButton.isEnabled = i < maxDoc
    }

    private fun openIndex() {
        val path = indexPathField.text.trim()
        if (path.isEmpty()) return

        try {
            val dir = FSDirectory.open(File(path).toPath())
            directoryReader = DirectoryReader.open(dir)
            indexSearcher = IndexSearcher(directoryReader)
            
            detectFields()
            
            val numDocs = directoryReader!!.numDocs()
            infoLabel.text = "Index Loaded. Documents: $numDocs. Fields detected: ${knownFields.size}"
            
        } catch (e: Exception) {
            JOptionPane.showMessageDialog(this, "Error opening index:\n${e.message}", "Error", JOptionPane.ERROR_MESSAGE)
            e.printStackTrace()
        }
    }

    private fun detectFields() {
        if (directoryReader == null) return
        
        knownFields.clear()
        val allFields = mutableSetOf<String>()
        
        // Robust way: Iterate all segments (leaves) and get FieldInfos
        // This finds ALL fields, whether stored or just indexed
        for (leaf in directoryReader!!.leaves()) {
            for (fieldInfo in leaf.reader().fieldInfos) {
                allFields.add(fieldInfo.name)
            }
        }
        
        knownFields.addAll(allFields.sorted())
        
        // Rebuild Table Model Columns
        val columns = mutableListOf("Doc ID", "Score")
        if (knownFields.isEmpty()) {
            columns.add("Content Preview (Fallback)")
        } else {
            columns.addAll(knownFields)
        }
        tableModel.setColumnIdentifiers(columns.toTypedArray())
        
        // Reset column widths
        resultsTable.columnModel.getColumn(0).preferredWidth = 60
        resultsTable.columnModel.getColumn(1).preferredWidth = 60
        for (i in 2 until resultsTable.columnCount) {
            resultsTable.columnModel.getColumn(i).preferredWidth = 150
        }
    }

    private fun showIndexInfo() {
        if (directoryReader == null) {
             JOptionPane.showMessageDialog(this, "No index loaded.")
             return
        }
        
        val sb = StringBuilder()
        sb.append("Index Statistics\n")
        sb.append("================\n")
        sb.append("Total Documents (including deleted): ${directoryReader!!.maxDoc()}\n")
        sb.append("Live Documents: ${directoryReader!!.numDocs()}\n")
        sb.append("Deleted Documents: ${directoryReader!!.maxDoc() - directoryReader!!.numDocs()}\n")
        sb.append("Has Deletions: ${directoryReader!!.hasDeletions()}\n")
        sb.append("Version: ${directoryReader!!.version}\n")
        sb.append("Index Commit: ${directoryReader!!.indexCommit?.segmentCount} segments\n")
        
        sb.append("\nDetected Fields (Sampled)\n")
        sb.append("-------------------------\n")
        knownFields.forEach { sb.append("- $it\n") }
        
        JOptionPane.showMessageDialog(this, JScrollPane(JTextArea(sb.toString()).apply { 
            rows = 20
            columns = 40
            isEditable = false 
        }), "Current Index Info", JOptionPane.INFORMATION_MESSAGE)
    }

    private fun search() {
        val queryStr = queryField.text.trim()
        if (queryStr.isEmpty()) return
        if (indexSearcher == null) {
            JOptionPane.showMessageDialog(this, "Please open an index first.")
            return
        }

        try {
            val query = if (knownFields.isNotEmpty()) {
                // Search across ALL detected fields
                val parser = MultiFieldQueryParser(knownFields.toTypedArray(), analyzer)
                parser.parse(queryStr)
            } else {
                // Fallback to "content"
                val parser = QueryParser("content", analyzer)
                parser.parse(queryStr)
            }
            
            val topDocs = indexSearcher!!.search(query, 100) // Increase limit to 100
            
            // Clear table
            tableModel.rowCount = 0
            
            for (scoreDoc in topDocs.scoreDocs) {
                val docId = scoreDoc.doc
                val doc = indexSearcher!!.doc(docId)
                
                // Build row data matching columns
                val rowData = java.util.Vector<Any>()
                rowData.add(docId)
                rowData.add(String.format("%.4f", scoreDoc.score))
                
                if (knownFields.isEmpty()) {
                    // Fallback: Find first stored field
                    var preview = ""
                    for (field in doc.fields) {
                        val value = field.stringValue()
                        if (value != null && value.isNotBlank()) {
                            preview = "${field.name()}: $value"
                            break
                        }
                    }
                    if (preview.length > 200) preview = preview.substring(0, 200) + "..."
                    rowData.add(preview)
                } else {
                    for (fieldName in knownFields) {
                        // Get all values for this field if multiple
                        val values = doc.getValues(fieldName)
                        if (values.isNotEmpty()) {
                            // Join multiple values, truncate if too long
                            var valStr = values.joinToString(", ")
                            if (valStr.length > 200) valStr = valStr.substring(0, 200) + "..."
                            rowData.add(valStr)
                        } else {
                            rowData.add("")
                        }
                    }
                }
                
                tableModel.addRow(rowData)
            }
            
            infoLabel.text = "Found ${topDocs.totalHits.value} hits. Showing top ${topDocs.scoreDocs.size}."

        } catch (e: Exception) {
            JOptionPane.showMessageDialog(this, "Search Error:\n${e.message}", "Error", JOptionPane.ERROR_MESSAGE)
        }
    }

    private fun showDocDetails(docId: Int) {
        if (directoryReader == null) return
        
        try {
            val doc = directoryReader!!.document(docId)
            val sb = StringBuilder()
            sb.append("Document ID: $docId\n")
            sb.append("Score: N/A (Direct Load)\n")
            sb.append("==================================================\n")
            
            for (field in doc.fields) {
                sb.append("Field: ${field.name()}\n")
                sb.append("  - Type: ${field.fieldType()}\n")
                sb.append("  - Value: ${field.stringValue()}\n")
                sb.append("--------------------------------------------------\n")
            }
            
            val textArea = JTextArea(sb.toString())
            textArea.font = java.awt.Font("Monospaced", java.awt.Font.PLAIN, 12)
            textArea.isEditable = false
            textArea.lineWrap = true // Don't wrap lines to preserve format? Or wrap?
            // Lucene fields can be huge, wrap is better usually.
            textArea.lineWrap = true
            textArea.wrapStyleWord = true
            
            val scroll = JScrollPane(textArea)
            scroll.preferredSize = Dimension(700, 500)
            
            JOptionPane.showMessageDialog(this, scroll, "Document $docId Details", JOptionPane.PLAIN_MESSAGE)
            
        } catch (e: Exception) {
            JOptionPane.showMessageDialog(this, "Error reading doc:\n${e.message}")
        }
    }
}

fun main() {
    try {
        UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName())
    } catch (e: Exception) {
        // ignore
    }
    
    SwingUtilities.invokeLater {
        val app = LuceneBrowser()
        app.isVisible = true
    }
}
