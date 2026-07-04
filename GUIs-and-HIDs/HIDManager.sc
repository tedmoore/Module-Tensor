SynthParamTarget {
	var <bus, <>synth;

	*new {
		arg bus, synth;

		Assert(bus.isKindOf(Bus) or: bus.isNil,"\"bus\" argument passed to SynthParamTarget is not of type \"Bus\" or nil. It is: %".format(bus));
		Assert(synth.isKindOf(Node) or: synth.isNil,"\"synth\" argument passed to SynthParamTarget is not of type \"Node\" or nil. It is: %".format(synth),true);

		^super.new.init(bus,synth);
	}

	init {
		arg bus_, synth_;
		bus = bus_;
		synth = synth_;
	}
}

HIDManager {

	const <key = \key;
	const <cc = \cc;
	const <midiNote = \midiNote;
	const <osc = \osc;

	// src integers for my unique MIDI controllers. this is
	// to be able to identify MIDI information coming from
	// the quneo as being different
	const quneoSrc = 645280742;
	const nanoKontrolSrc = -513613690;

	// toggle types for keyboard keys so we know what kind of
	// key it is
	const <advanceToggle = \advanceToggle;
	const <momentaryToggle = \momentaryToggle;
	const <momentaryToggleInv = \momentaryToggleInv;

	classvar <guis;
	classvar <assignments;
	classvar <waitingForAssignment = false;
	classvar <currentWaitingGUIAddress;
	classvar postAssignAction;
	classvar <moduleTensor;
	classvar quneo;
	classvar keyModes;
	classvar <keyModifiersState = 0;

	*save {
		var dict = IdentityDictionary.new;
		dict[\assignments] = assignments;
		dict[\keyModes] = keyModes;
		dict[\queno] = quneo.save;
		^dict
	}

	*load {
		arg dict, mode;
		if(mode == StateSaver.systemLoad){
			assignments = dict[\assignments] ? assignments;
			keyModes = dict[\keyModes] ? keyModes;
			quneo !? quneo.load(dict[\queno]);
			this.setLayer(moduleTensor.currentLayer);
		}
	}

	*initClass {
		assignments = OrderedIdentityDictionary.new;
		guis = OrderedIdentityDictionary.new;
		keyModes = OrderedIdentityDictionary.new;
		keyModes['/key/0'] = IdentityDictionary.newFrom([\character,$a,\mode,HIDManager.advanceToggle]);
		keyModes['/key/11'] = IdentityDictionary.newFrom([\character,$b,\mode,HIDManager.advanceToggle]);
		keyModes['/key/8'] = IdentityDictionary.newFrom([\character,$c,\mode,HIDManager.advanceToggle]);
		keyModes['/key/2'] = IdentityDictionary.newFrom([\character,$d,\mode,HIDManager.advanceToggle]);
		keyModes['/key/14'] = IdentityDictionary.newFrom([\character,$e,\mode,HIDManager.advanceToggle]);
		keyModes['/key/3'] = IdentityDictionary.newFrom([\character,$f,\mode,HIDManager.advanceToggle]);
		keyModes['/key/5'] = IdentityDictionary.newFrom([\character,$g,\mode,HIDManager.advanceToggle]);
		keyModes['/key/4'] = IdentityDictionary.newFrom([\character,$h,\mode,HIDManager.advanceToggle]);
		keyModes['/key/34'] = IdentityDictionary.newFrom([\character,$i,\mode,HIDManager.advanceToggle]);
		keyModes['/key/38'] = IdentityDictionary.newFrom([\character,$j,\mode,HIDManager.advanceToggle]);
		keyModes['/key/40'] = IdentityDictionary.newFrom([\character,$k,\mode,HIDManager.advanceToggle]);
		keyModes['/key/37'] = IdentityDictionary.newFrom([\character,$l,\mode,HIDManager.advanceToggle]);
		keyModes['/key/46'] = IdentityDictionary.newFrom([\character,$m,\mode,HIDManager.advanceToggle]);
		keyModes['/key/45'] = IdentityDictionary.newFrom([\character,$n,\mode,HIDManager.advanceToggle]);
		keyModes['/key/31'] = IdentityDictionary.newFrom([\character,$o,\mode,HIDManager.advanceToggle]);
		keyModes['/key/35'] = IdentityDictionary.newFrom([\character,$p,\mode,HIDManager.advanceToggle]);
		keyModes['/key/12'] = IdentityDictionary.newFrom([\character,$q,\mode,HIDManager.advanceToggle]);
		keyModes['/key/15'] = IdentityDictionary.newFrom([\character,$r,\mode,HIDManager.advanceToggle]);
		keyModes['/key/1'] = IdentityDictionary.newFrom([\character,$s,\mode,HIDManager.advanceToggle]);
		keyModes['/key/17'] = IdentityDictionary.newFrom([\character,$t,\mode,HIDManager.advanceToggle]);
		keyModes['/key/32'] = IdentityDictionary.newFrom([\character,$u,\mode,HIDManager.advanceToggle]);
		keyModes['/key/9'] = IdentityDictionary.newFrom([\character,$v,\mode,HIDManager.advanceToggle]);
		keyModes['/key/13'] = IdentityDictionary.newFrom([\character,$w,\mode,HIDManager.advanceToggle]);
		keyModes['/key/7'] = IdentityDictionary.newFrom([\character,$x,\mode,HIDManager.advanceToggle]);
		keyModes['/key/16'] = IdentityDictionary.newFrom([\character,$y,\mode,HIDManager.advanceToggle]);
		keyModes['/key/6'] = IdentityDictionary.newFrom([\character,$z,\mode,HIDManager.advanceToggle]);
		keyModes['/key/29'] = IdentityDictionary.newFrom([\character,$0,\mode,HIDManager.advanceToggle]);
		keyModes['/key/18'] = IdentityDictionary.newFrom([\character,$1,\mode,HIDManager.advanceToggle]);
		keyModes['/key/19'] = IdentityDictionary.newFrom([\character,$2,\mode,HIDManager.advanceToggle]);
		keyModes['/key/20'] = IdentityDictionary.newFrom([\character,$3,\mode,HIDManager.advanceToggle]);
		keyModes['/key/21'] = IdentityDictionary.newFrom([\character,$4,\mode,HIDManager.advanceToggle]);
		keyModes['/key/23'] = IdentityDictionary.newFrom([\character,$5,\mode,HIDManager.advanceToggle]);
		keyModes['/key/22'] = IdentityDictionary.newFrom([\character,$6,\mode,HIDManager.advanceToggle]);
		keyModes['/key/26'] = IdentityDictionary.newFrom([\character,$7,\mode,HIDManager.advanceToggle]);
		keyModes['/key/28'] = IdentityDictionary.newFrom([\character,$8,\mode,HIDManager.advanceToggle]);
		keyModes['/key/25'] = IdentityDictionary.newFrom([\character,$9,\mode,HIDManager.advanceToggle]);
		keyModes['/key/50'] = IdentityDictionary.newFrom([\character,$`,\mode,HIDManager.advanceToggle]);
		keyModes['/key/27'] = IdentityDictionary.newFrom([\character,$-,\mode,HIDManager.advanceToggle]);
		keyModes['/key/24'] = IdentityDictionary.newFrom([\character,$=,\mode,HIDManager.advanceToggle]);
		keyModes['/key/33'] = IdentityDictionary.newFrom([\character,$[,\mode,HIDManager.advanceToggle]);
		keyModes['/key/30'] = IdentityDictionary.newFrom([\character,$],\mode,HIDManager.advanceToggle]);
		keyModes['/key/41'] = IdentityDictionary.newFrom([\character,$;,\mode,HIDManager.advanceToggle]);
		keyModes['/key/39'] = IdentityDictionary.newFrom([\character,$',\mode,HIDManager.advanceToggle]);
		keyModes['/key/43'] = IdentityDictionary.newFrom([\character,$,,\mode,HIDManager.advanceToggle]);
		keyModes['/key/47'] = IdentityDictionary.newFrom([\character,$.,\mode,HIDManager.advanceToggle]);
		keyModes['/key/44'] = IdentityDictionary.newFrom([\character,$/,\mode,HIDManager.advanceToggle]);
	}

	*new{
		arg moduleTensor_;

		moduleTensor = moduleTensor_;

		this.createListeners;
	}

	*hidRequestedFor {
		arg guiAddress, action;
		currentWaitingGUIAddress = guiAddress.asSymbol;
		waitingForAssignment = true;
		postAssignAction = action;
	}

	*assign {
		arg hidAddress, guiAddress;

		if(assignments.includesKey(hidAddress).not){
			assignments[hidAddress] = {IdentitySet.new} ! ModuleTensor.numLayers;
		};

		assignments[hidAddress][moduleTensor.currentLayer].add(guiAddress.asSymbol);

		defer{ guis[guiAddress.asSymbol].assignmentButton.setState(true) };
	}

	*clearAllHIDAssignments {
		arg guiAddress, action;

		assignments.do{ // go through every hid address
			arg layersArray;
			layersArray.do{ // for all layers
				arg layerSet;
				layerSet.remove(guiAddress); // try to remove this gui address
			}
		};

		if(guis[guiAddress].notNil){ guis[guiAddress].assignmentButton.setState(false) };

		action.value;
	}

	*unassignHID {
		arg guiAddress, hidAddress, action;
		assignments[hidAddress].do{
			arg layerSet;
			"layer set: %".format(layerSet).postln;
			layerSet.remove(guiAddress); // try to remove this gui address
		};

		if(guis[guiAddress].notNil){ guis[guiAddress].assignmentButton.setState(false) };

		action.value;
	}

	*assignHID {
		arg hidAddress;
		this.assign(hidAddress,currentWaitingGUIAddress);

		currentWaitingGUIAddress = nil;
		waitingForAssignment = false;

		postAssignAction.value;
		postAssignAction = nil;
	}

	*dataFromHID {
		arg hidAddress, val /*val should be normalized coming in here*/, typeOfMessage;

		if(waitingForAssignment){
			this.assignHID(hidAddress);
		}{
			this.executeGUI(hidAddress,typeOfMessage,val);
		};
	}

	*executeGUI {
		arg hidAddress, typeOfMessage, val;

		if(assignments.includesKey(hidAddress)){

			// array, 1 idx per layer
			assignments[hidAddress][moduleTensor.currentLayer].do{
				arg guiAddress;

				if(guis.includesKey(guiAddress)){

					defer{ // any gui updating is going to need to be defered

						guis[guiAddress].class.switch(
							MT_Toggle,{ this.executeToggle(hidAddress,typeOfMessage,guiAddress,val) },
							MT_Button,{ if(val.asBoolean){ guis[guiAddress].doAction } },
							{ guis[guiAddress].valueActionNormalized_(val,StateSaver.active) }
						);

					};
				}
			};
		}

	}

	*executeToggle {
		arg hidAddress, typeOfMessage, guiAddress, val;
		typeOfMessage.switch(
			HIDManager.key,{ this.executeToggleKey(hidAddress, guiAddress, val) },
			HIDManager.cc,{ if(val == 1){ this.executeToggleAdvance(guiAddress) } },
			HIDManager.midiNote,{ guis[guiAddress].valueAction_(val,StateSaver.active) },
			HIDManager.osc,{ guis[guiAddress].valueAction_(val,StateSaver.active) },
			{
				Error("% type of message % not understood".format(thisMethod,typeOfMessage)).throw;
			}
		)
	}

	*executeToggleAdvance {
		arg guiAddress;
		guis[guiAddress].valueAction_((guis[guiAddress].value + 1) % guis[guiAddress].gui.states.size,StateSaver.active)
	}

	*executeToggleKey {
		arg hidAddress, guiAddress, val;
		keyModes[hidAddress][\mode].switch(
			HIDManager.advanceToggle,{ if(val == 1){ this.executeToggleAdvance(guiAddress) } },
			HIDManager.momentaryToggle,   { guis[guiAddress].valueAction_(val,StateSaver.active)   },
			HIDManager.momentaryToggleInv,{	guis[guiAddress].valueAction_(1-val,StateSaver.active) },
			{ Error("% key mode % not recognized".format(thisMethod,keyModes[hidAddress][\mode])).throw }
		)
	}

	*addGui {
		arg address, gui;
		guis[address.asSymbol] = gui;
	}

	*removeGui {
		arg address;

		// it has to be removed because the gui is destroyed
		guis[address.asSymbol] = nil;

		assignments.do{
			arg layers;  // array, 1 index per layer
			layers.do{
				arg set; // IdentitySet containing gui addresses
				set.remove(address); // will do nothing if the address is not in the set
			};
		};
	}

	*setLayer {
		arg newLayer;
		this.unmatchAllHandles;
		if(quneo.notNil){quneo.showPadModes};
		defer{ this.updateAllAssignButtons };
	}

	*updateAllAssignButtons {
		arg action;

		// turn off every single assignment button
		guis.do{
			arg gui;
			gui.assignmentButton.setState(false);
		};

		// turn on the assignmet buttons for this layer
		assignments.do{
			arg layers;
			layers[moduleTensor.currentLayer].do{
				arg guiAddress;
				if(guis.includesKey(guiAddress)){guis[guiAddress].assignmentButton.setState(true)};
			};
		};

		action.value;
	}

	*showAllHIDsFor {
		arg guiAddress, winBounds;
		// TODO: if win bounds are passed, make the window there,
		// if not put it in center
		var found_hidAddresses = IdentityDictionary.new;
		var win;

		// go though all the assignments in the HIDManager
		assignments.keysValuesDo{
			arg hidAddress, layers;

			// for each hidAddress go through each layer
			var foundLayers = layers.collect{
				arg set;
				// see if that layer's set of guiAddresses is specified for this hidAddress
				// if it is, we'll get a true
				set.includes(guiAddress);
			};

			// if the guiAddress in question was found in any of the layers for
			// currently being searched hidAdress
			if(foundLayers.includes(true)){
				// add it to the dictionary so we know that for the guiAddress in
				// question, there is a relevant hidAddress and we know what layers
				// it is for
				found_hidAddresses[hidAddress] = foundLayers;
			};
		};

		thisMethod.postln;
		found_hidAddresses.postln;
		found_hidAddresses.dopostln;

		// if there are no hidAddresses for this gui, just make sure the assignment button is "off"
		if(found_hidAddresses.size == 0){guis[guiAddress].assignmentButton.setState(false)};

		win = Window.centered(guiAddress,700,300);

		win.layout = VLayout().spacing_(0);

		// button for adding...
		win.layout.add(
			Button()
			.states_([["Add"]])
			.action_{
				arg but;
				this.hidRequestedFor(guiAddress:guiAddress,action:{
					forkIfNeeded({
						win.close;
						this.showAllHIDsFor(guiAddress:guiAddress);
					},AppClock);
				});
			}
		);

		// for each hidAddress that was found for the guiAddress in question
		found_hidAddresses.keysValuesDo{
			arg hidAddress, layer_set, i;
			var layout = HLayout().spacing_(0).margins_(0);

			// add a button to completely remove it
			layout.add(
				Button()
				.states_([["X",Color.black,Color.red]])
				.action_{
					this.unassignHID(hidAddress:hidAddress,guiAddress:guiAddress,action:{
						win.close;
						this.updateAllAssignButtons({
							this.showAllHIDsFor(guiAddress);
						});
					});
				}
			);

			layout.add(StaticText().string_(hidAddress));

			// and a button for each of the layers so that it can be easily added to other layers
			ModuleTensor.colors[\layers].do{
				arg layer_color, layer_i;

				layout.add(
					Button()
					.states_([["",Color.black,layer_color.copy.val_(0.3)],["",Color.black,layer_color]])
					.action_({
						arg b;
						if(b.value.asBoolean){
							assignments[hidAddress][layer_i].add(guiAddress);
						}{
							assignments[hidAddress][layer_i].remove(guiAddress);
						};
						win.close;
						this.updateAllAssignButtons({
							this.showAllHIDsFor(guiAddress);
						});
					})
					.value_(layer_set[layer_i])
					.fixedSize_(20)
				);

			};

			win.layout.add(layout);
		};

		// win.center;
		win.front;
	}

	*unmatchAllHandles {
		guis.do{
			arg v;
			if(v.isKindOf(MT_Handle)){ v.matched_(false); }
		};
	}

	*createListeners {
		var keysDown = IdentityDictionary.new;
		var sources = MIDIClient.sources.collect{
			arg m;
			m.name.asSymbol;
		};

		quneo = QuNeoParser(quneoSrc,sources.includes(\QUNEO).not);

		// =============== OSC RECEIVER =========================
		thisProcess.addOSCRecvFunc({
			arg msg, time, addr, port;

			if(addr.port != 57110){
				var senderAddress;
				var msg0 = msg[0].asString;

				this.dataFromHID(
					hidAddress:"/osc/%/%".format(addr.port,msg0).asSymbol,
					val: msg[1],
					typeOfMessage: HIDManager.osc
				);

			};
		});

		// ===================== KEYBOARD INPUT RECEIVER ======================
		QView.globalKeyDownAction_({
			arg view, char, mod, uni, key;

			keyModifiersState = mod;

			if(keysDown[key] != true){
				keysDown[key] = true;
				this.dataFromHID(
					hidAddress:"/key/%".format(key).asSymbol,
					val:1,
					typeOfMessage:HIDManager.key
				);
			}
		});
		QView.globalKeyUpAction_({
			arg view, char, mod, uni, key;

			keyModifiersState = mod;

			this.dataFromHID(
				hidAddress:"/key/%".format(key).asSymbol,
				val:0,
				typeOfMessage:HIDManager.key
			);
			keysDown[key] = false;
		});
		// ====================== CC RECEIVER ==============================
		// midi listener
		MIDIFunc.cc({
			arg val, num, chan, src;

			src.switch(
				quneoSrc,{
					// if it came from the quneo, do this:
					quneo.cc(val,num,chan,src);
				},
				nanoKontrolSrc,{
					this.dataFromHID(
						hidAddress:"/cc/nanoKontrol/%/%".format(chan,num).asSymbol,
						val:val/127,
						typeOfMessage:HIDManager.cc
					);
				},
				{
					// otherwise, do this:
					this.dataFromHID(
						hidAddress:"/cc/%/%/%".format(src,chan,num).asSymbol,
						val:val/127,
						typeOfMessage:HIDManager.cc
					);
			});
		});
		// ======================= NOTE ON RECEIVER =====================
		MIDIFunc.noteOn({
			arg val, note, chan, src;

			src.switch(
				quneoSrc,{
					// if it came from the quneo, do this:
					quneo.noteOn(val,note,chan,src);
				},{
					// otherwise, do this:
					this.dataFromHID(
						hidAddress:"/noteOn/%/%/%".format(src,chan,note).asSymbol,
						val:val/127,
						typeOfMessage:HIDManager.midiNote;
					);
			});
		});

		MIDIFunc.noteOff({
			arg val, note, chan, src;
			src.switch(
				quneoSrc,{
					// if it came from the quneo, do this:
					quneo.noteOff(val,note,chan,src);
				},
				{
					// otherwise, do this:
					this.dataFromHID(
						hidAddress:"/noteOff/%/%/%".format(src,chan,note).asSymbol,
						val:val,
						typeOfMessage:HIDManager.midiNote;
					);
			});
		});

		BendResponder({
			arg src, chan, value;
		});

		MIDIFunc.polytouch({
			arg val, num, chan, src;
		});
	}

	*editKeyModes {
		var win = Window("Key Modes",Rect(0,0,460,800),scroll:true);
		var layouts = [VLayout(),VLayout()];

		keyModes.keysValuesDo{
			arg keynum, ev, i;
			var currentVal;
			var l;

			ev[\mode].switch(
				HIDManager.advanceToggle,     {currentVal = 0},
				HIDManager.momentaryToggle,   {currentVal = 1},
				HIDManager.momentaryToggleInv,{currentVal = 2}
			);

			l = HLayout(
				StaticText().string_(ev[\character]).maxWidth_(40).align_(\right),
				Button()
				.states_([
					["Advance Toggle",Color.black,ModuleTensor.colors[\tricolorToggles][0]],
					["Momentary Toggle",Color.black,ModuleTensor.colors[\tricolorToggles][1]],
					["Momentary Toggle Inv",Color.black,ModuleTensor.colors[\tricolorToggles][2]]
				])
				.action_({
					arg but;
					keyModes[keynum][\mode] = [
						HIDManager.advanceToggle,
						HIDManager.momentaryToggle,
						HIDManager.momentaryToggleInv
					][but.value];
				})
				.value_(currentVal)
			);

			layouts[(i / (keyModes.size * 0.5)).asInteger].add(l);
		};

		win.layout = HLayout(*layouts);

		win.front;
	}
}
